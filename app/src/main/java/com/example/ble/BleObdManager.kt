package com.example.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.util.Log
import com.example.data.BleDeviceInfo
import com.example.data.ConnectionState
import com.example.data.GattDebugInfo
import com.example.data.ObdPid
import com.example.data.ObdPidParser
import com.example.data.PidStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Low-overhead, header-grouped BLE GATT OBD2 scheduler tuned for Nexas Nexlink on Mazda MX-5 ND.
 *
 * Key optimizations:
 * - Polls ONLY the PIDs currently displayed on the active screen (AA or foreground phone app).
 * - Idles silently when neither screen is visible to save Nexlink bandwidth and phone battery.
 * - Uses 3 user-configurable polling classes (Fast / Medium / Slow) with per-PID overrides.
 * - Groups due PIDs by CAN header (7E0 -> 720 -> 760) to minimize expensive ATSH round-trips.
 * - Automatic 5-minute backoff after 3 consecutive NO DATA / negative responses.
 * - On-demand sequential "Verifica PID su auto" mode that tests every catalog PID once.
 */
@SuppressLint("MissingPermission")
class BleObdManager(
    private val context: Context,
    private val onPidValue: (ObdPid, Float) -> Unit,
    private val onPidStatus: (ObdPid, PidStatus) -> Unit,
    private val getActiveDisplayedPids: () -> List<ObdPid>,
    private val isPollingAllowed: () -> Boolean,
    private val getPollingIntervalMs: (ObdPid) -> Long,
    private val getMinCommandGapMs: () -> Long,
    private val getUseGenericOilPid: () -> Boolean,
    private val onUnexpectedDisconnect: (String) -> Unit = {}
) {
    private val tag = "BleObdManager"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BleDeviceInfo>>(emptyList())
    val discoveredDevices: StateFlow<List<BleDeviceInfo>> = _discoveredDevices.asStateFlow()

    private val _gattDebug = MutableStateFlow(GattDebugInfo())
    val gattDebug: StateFlow<GattDebugInfo> = _gattDebug.asStateFlow()

    private val seenDevices = ConcurrentHashMap<String, BleDeviceInfo>()
    private val nextDueMs = ConcurrentHashMap<ObdPid, Long>()
    private val consecutiveFailures = ConcurrentHashMap<ObdPid, Int>()
    private val backoffUntilMs = ConcurrentHashMap<ObdPid, Long>()

    @Volatile
    private var verifyRequested: Boolean = false

    private var activeGatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null
    private var currentDeviceName: String = ""
    private var currentDeviceAddress: String = ""
    private var currentHeader: String = ""
    private var rollingLatencyMs: Long = 0L

    private var scanJob: Job? = null
    private var pollingJob: Job? = null
    private var isScanning = false
    @Volatile
    private var wasConnectedSession = false
    @Volatile
    private var manualDisconnect = false

    private val responseBuffer = StringBuilder()
    @Volatile
    private var pendingResponse: CompletableDeferred<String>? = null
    @Volatile
    private var notifyDescriptorReady: CompletableDeferred<Boolean>? = null

    private val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private val knownObdServices = listOf(
        UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
        UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb"),
        UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e"),
        UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455"),
        UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2")
    )

    private val obdKeywords = listOf(
        "nexlink", "nexas", "obd", "elm", "vgate", "icar", "veepeak", "vlink", "carista", "ios-vlink", "ble-obd"
    )

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = runCatching { device.name }.getOrNull()
                ?: result.scanRecord?.deviceName
                ?: return
            if (name.isBlank()) return

            val lower = name.lowercase()
            val hasObdService = result.scanRecord?.serviceUuids?.any { it.uuid in knownObdServices } == true
            val isLikely = hasObdService || obdKeywords.any { lower.contains(it) }

            val info = BleDeviceInfo(
                name = name.trim(),
                address = device.address,
                rssi = result.rssi,
                isLikelyObd = isLikely
            )
            seenDevices[device.address] = info
            _discoveredDevices.value = seenDevices.values
                .sortedWith(compareByDescending<BleDeviceInfo> { it.isLikelyObd }.thenByDescending { it.rssi })
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e(tag, "BLE scan failed: $errorCode")
            appendLog("ERR scan BLE codice $errorCode")
            isScanning = false
            _connectionState.value = ConnectionState.Error("Errore scansione BLE ($errorCode)")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog("GATT status=$status, stato=$newState")
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    appendLog("Connesso GATT a $currentDeviceName")
                    _connectionState.value = ConnectionState.Initializing(currentDeviceName)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        gatt.requestMtu(185)
                    } else {
                        gatt.discoverServices()
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    val droppedName = currentDeviceName
                    val shouldNotify = wasConnectedSession && !manualDisconnect
                    wasConnectedSession = false
                    appendLog("Disconnesso da $droppedName")
                    stopPolling()
                    cleanupGatt()
                    _connectionState.value = ConnectionState.Disconnected
                    if (shouldNotify) {
                        onUnexpectedDisconnect(droppedName)
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            _gattDebug.update { it.copy(mtu = mtu) }
            appendLog("MTU negoziato: $mtu (status=$status)")
            gatt.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog("Scoperta servizi fallita: $status")
                _connectionState.value = ConnectionState.Error("Servizi GATT non trovati")
                return
            }

            val pair = findSerialCharacteristics(gatt)
            if (pair == null) {
                appendLog("Nessuna coppia Write/Notify trovata!")
                _connectionState.value = ConnectionState.Error("Profilo seriale BLE non supportato")
                disconnect()
                return
            }

            val (serviceUuid, writer, notifier) = pair
            writeCharacteristic = writer
            notifyCharacteristic = notifier
            _gattDebug.update {
                it.copy(
                    serviceUuid = shortUuid(serviceUuid),
                    writeUuid = shortUuid(writer.uuid),
                    notifyUuid = shortUuid(notifier.uuid)
                )
            }
            appendLog("UART trovato: svc=${shortUuid(serviceUuid)} TX=${shortUuid(writer.uuid)} RX=${shortUuid(notifier.uuid)}")

            scope.launch {
                val enabled = enableNotifications(gatt, notifier)
                if (enabled) {
                    startElmSession()
                } else {
                    appendLog("Impossibile attivare notifiche RX")
                    _connectionState.value = ConnectionState.Error("Notifiche GATT non abilitate")
                    disconnect()
                }
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (descriptor.uuid == cccdUuid) {
                notifyDescriptorReady?.complete(status == BluetoothGatt.GATT_SUCCESS)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: return
            handleIncomingBytes(bytes)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingBytes(value)
        }
    }

    fun startScan(durationMs: Long = 10_000L) {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _connectionState.value = ConnectionState.Error("Bluetooth spento o non disponibile")
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _connectionState.value = ConnectionState.Error("Scanner BLE non disponibile")
            return
        }

        stopScan()
        seenDevices.clear()
        _discoveredDevices.value = emptyList()
        _connectionState.value = ConnectionState.Scanning
        isScanning = true
        appendLog("Avvio scansione BLE...")

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, scanCallback)
        }.onFailure {
            isScanning = false
            _connectionState.value = ConnectionState.Error("Permessi Bluetooth mancanti")
            appendLog("ERR avvio scan: ${it.message}")
            return
        }

        scanJob = scope.launch {
            delay(durationMs)
            stopScan()
            if (_connectionState.value is ConnectionState.Scanning) {
                _connectionState.value = ConnectionState.Disconnected
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        if (isScanning) {
            isScanning = false
            runCatching {
                bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
            }
            appendLog("Scansione terminata")
        }
    }

    fun connect(address: String, displayName: String) {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _connectionState.value = ConnectionState.Error("Attiva il Bluetooth per connetterti")
            return
        }
        stopScan()
        disconnect()

        resetSchedulerCaches()
        manualDisconnect = false
        wasConnectedSession = false
        currentDeviceAddress = address
        currentDeviceName = displayName.ifBlank { "Nexlink BLE" }
        currentHeader = ""
        _connectionState.value = ConnectionState.Connecting(currentDeviceName)
        appendLog("Connessione a $currentDeviceName ($address)...")

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            _connectionState.value = ConnectionState.Error("Indirizzo MAC non valido")
            return
        }

        activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, gattCallback)
        }
    }

    fun disconnect() {
        manualDisconnect = true
        wasConnectedSession = false
        verifyRequested = false
        stopPolling()
        pendingResponse?.cancel()
        pendingResponse = null
        notifyDescriptorReady?.cancel()
        notifyDescriptorReady = null
        currentHeader = ""
        resetSchedulerCaches()
        cleanupGatt()
        _gattDebug.update { it.copy(isPollingIdle = false, isVerifyingPids = false, avgLatencyMs = 0L) }
        _connectionState.value = ConnectionState.Disconnected
    }

    fun requestPidVerification() {
        if (_connectionState.value !is ConnectionState.Connected) {
            appendLog("Connetti il Nexlink prima di verificare i PID")
            return
        }
        clearBackoff()
        verifyRequested = true
        appendLog("Richiesta verifica completa PID su auto...")
    }

    fun clearBackoff() {
        consecutiveFailures.clear()
        backoffUntilMs.clear()
        nextDueMs.clear()
    }

    private fun resetSchedulerCaches() {
        nextDueMs.clear()
        consecutiveFailures.clear()
        backoffUntilMs.clear()
        rollingLatencyMs = 0L
    }

    private fun cleanupGatt() {
        runCatching { activeGatt?.disconnect() }
        runCatching { activeGatt?.close() }
        activeGatt = null
        writeCharacteristic = null
        notifyCharacteristic = null
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun findSerialCharacteristics(
        gatt: BluetoothGatt
    ): Triple<UUID, BluetoothGattCharacteristic, BluetoothGattCharacteristic>? {
        val services = gatt.services ?: return null
        val ordered = services.sortedBy { svc ->
            val idx = knownObdServices.indexOf(svc.uuid)
            if (idx >= 0) idx else Int.MAX_VALUE
        }
        for (service in ordered) {
            val chars = service.characteristics ?: continue
            val writer = chars.firstOrNull { c ->
                val p = c.properties
                (p and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                    (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
            }
            val notifier = chars.firstOrNull { c ->
                val p = c.properties
                (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                    (p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
            }
            if (writer != null && notifier != null) {
                return Triple(service.uuid, writer, notifier)
            }
        }
        return null
    }

    private suspend fun enableNotifications(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic
    ): Boolean {
        val ok = gatt.setCharacteristicNotification(characteristic, true)
        if (!ok) return false
        val descriptor = characteristic.getDescriptor(cccdUuid) ?: return true
        val value = if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        }
        val deferred = CompletableDeferred<Boolean>()
        notifyDescriptorReady = deferred

        val initiated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, value) == BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = value
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
        if (!initiated) return false
        return withTimeoutOrNull(3000L) { deferred.await() } ?: false
    }

    private fun handleIncomingBytes(bytes: ByteArray) {
        val chunk = bytes.decodeToString()
        synchronized(responseBuffer) {
            responseBuffer.append(chunk)
            if (responseBuffer.contains('>')) {
                val complete = responseBuffer.toString()
                responseBuffer.clear()
                pendingResponse?.complete(complete)
            }
        }
    }

    private suspend fun sendCommand(command: String, timeoutMs: Long = 1200L): Pair<String?, Long> {
        val gatt = activeGatt ?: return null to 0L
        val writer = writeCharacteristic ?: return null to 0L
        synchronized(responseBuffer) { responseBuffer.clear() }
        val deferred = CompletableDeferred<String>()
        pendingResponse = deferred

        val startMs = System.currentTimeMillis()
        val payload = (command + "\r").toByteArray(Charsets.US_ASCII)
        val writeType = if ((writer.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        val sent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(writer, payload, writeType) == BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            writer.writeType = writeType
            @Suppress("DEPRECATION")
            writer.value = payload
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(writer)
        }
        if (!sent) {
            pendingResponse = null
            return null to 0L
        }
        val resp = withTimeoutOrNull(timeoutMs) { deferred.await() }.also {
            pendingResponse = null
        }
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        if (resp != null) {
            rollingLatencyMs = if (rollingLatencyMs == 0L) elapsed else (rollingLatencyMs * 4 + elapsed) / 5
            _gattDebug.update { it.copy(avgLatencyMs = rollingLatencyMs) }
        }
        return resp to elapsed
    }

    private suspend fun ensureHeader(targetHeader: String?) {
        if (targetHeader == null || targetHeader == currentHeader) return
        val (res, _) = sendCommand("ATSH$targetHeader", 900L)
        sendCommand("ATCRA", 600L)
        currentHeader = targetHeader
        _gattDebug.update { it.copy(activeHeader = targetHeader) }
        appendLog("ATSH$targetHeader -> ${cleanLog(res)}")
    }

    private fun startElmSession() {
        stopPolling()
        pollingJob = scope.launch {
            val initSequence = listOf(
                "ATZ" to 2500L,   // Reset
                "ATE0" to 1200L,  // Echo off
                "ATL0" to 1200L,  // Linefeeds off
                "ATS0" to 1200L,  // Spaces off
                "ATH0" to 1200L,  // Headers off
                "ATCAF1" to 1000L,// CAN auto formatting on
                "ATAT1" to 1000L, // Adaptive timing (safe for Nexlink + slow ECUs)
                "ATSP6" to 2200L  // ISO 15765-4 CAN 11-bit 500kbps (Mazda HS-CAN)
            )
            for ((cmd, timeout) in initSequence) {
                if (!isActive) return@launch
                val (res, _) = sendCommand(cmd, timeout)
                appendLog("> $cmd < ${cleanLog(res)}")
                delay(100L)
            }

            wasConnectedSession = true
            _connectionState.value = ConnectionState.Connected(currentDeviceName, currentDeviceAddress)
            appendLog("MiatAA pronto — scheduler 3 classi attivo")

            while (isActive && activeGatt != null) {
                if (verifyRequested) {
                    verifyRequested = false
                    runFullPidVerification()
                    continue
                }

                if (!isPollingAllowed()) {
                    _gattDebug.update { it.copy(isPollingIdle = true) }
                    delay(400L)
                    continue
                }

                val activePids = getActiveDisplayedPids().distinct()
                if (activePids.isEmpty()) {
                    _gattDebug.update { it.copy(isPollingIdle = true) }
                    delay(400L)
                    continue
                }

                _gattDebug.update { it.copy(isPollingIdle = false) }
                val now = System.currentTimeMillis()

                // Pick only PIDs that are both due AND not in NO DATA backoff
                val duePids = activePids.filter { pid ->
                    val due = nextDueMs[pid] ?: 0L
                    val backoff = backoffUntilMs[pid] ?: 0L
                    now >= due && now >= backoff
                }

                if (duePids.isEmpty()) {
                    val nextWake = activePids.minOfOrNull { pid ->
                        maxOf(nextDueMs[pid] ?: 0L, backoffUntilMs[pid] ?: 0L)
                    } ?: (now + 250L)
                    val waitMs = (nextWake - now).coerceIn(30L, 500L)
                    delay(waitMs)
                    continue
                }

                // Group by active CAN header first to avoid unnecessary ATSH switches
                val chosen = duePids.firstOrNull { it.header == currentHeader }
                    ?: duePids.firstOrNull { it.header == null }
                    ?: duePids.minByOrNull { nextDueMs[it] ?: 0L }
                    ?: continue

                pollSinglePid(chosen, isVerification = false)
                delay(getMinCommandGapMs().coerceIn(25L, 250L))
            }
        }
    }

    private suspend fun runFullPidVerification() {
        val ordered = ObdPid.entries.sortedWith(
            compareBy<ObdPid> {
                when (it.header) {
                    null -> 0
                    "7E0" -> 1
                    "720" -> 2
                    "760" -> 3
                    else -> 4
                }
            }
        )
        _gattDebug.update {
            it.copy(isPollingIdle = false, isVerifyingPids = true, verifyProgress = 0, verifyTotal = ordered.size)
        }
        var okCount = 0
        ordered.forEachIndexed { idx, pid ->
            if (activeGatt == null) return
            val ok = pollSinglePid(pid, isVerification = true)
            if (ok) okCount++
            _gattDebug.update { it.copy(verifyProgress = idx + 1) }
            delay(getMinCommandGapMs().coerceIn(45L, 160L))
        }
        appendLog("Verifica completata: $okCount/${ordered.size} PID OK")
        _gattDebug.update { it.copy(isVerifyingPids = false) }
    }

    private suspend fun pollSinglePid(pid: ObdPid, isVerification: Boolean): Boolean {
        val now = System.currentTimeMillis()
        ensureHeader(pid.header)

        val useGenericOil = getUseGenericOilPid()
        val cmd = if (pid == ObdPid.OIL_TEMP && useGenericOil) "015C" else pid.command
        val timeoutMs = when (pid.header) {
            "720", "760" -> 1100L
            else -> 900L
        }
        val (raw, _) = sendCommand(cmd, timeoutMs)
        val parsed = if (raw != null) {
            ObdPidParser.parseResponse(pid, raw, oilUseGenericMode01 = useGenericOil)
        } else {
            null
        }

        // Schedule next poll strictly according to this PID's configured class interval
        nextDueMs[pid] = now + getPollingIntervalMs(pid).coerceAtLeast(100L)

        if (parsed != null) {
            consecutiveFailures[pid] = 0
            backoffUntilMs.remove(pid)
            onPidStatus(pid, PidStatus.SUPPORTED)
            onPidValue(pid, parsed)
            if (isVerification) {
                appendLog("OK ${pid.shortLabel} ($cmd) = ${String.format(java.util.Locale.US, "%.2f", parsed)}")
            }
            return true
        } else {
            if (isVerification) {
                onPidStatus(pid, PidStatus.UNSUPPORTED)
                backoffUntilMs[pid] = now + BACKOFF_MS
                appendLog("N/D ${pid.shortLabel} ($cmd) -> ${cleanLog(raw)}")
            } else {
                val misses = (consecutiveFailures[pid] ?: 0) + 1
                consecutiveFailures[pid] = misses
                if (misses >= 3) {
                    onPidStatus(pid, PidStatus.UNSUPPORTED)
                    backoffUntilMs[pid] = now + BACKOFF_MS
                    appendLog("Pausa 5m ${pid.shortLabel} (NO DATA x3)")
                }
            }
            return false
        }
    }

    private fun cleanLog(raw: String?): String =
        raw?.replace("\r", " ")?.replace("\n", "")?.replace(">", "")?.trim()?.ifEmpty { "ok" } ?: "timeout"

    private fun shortUuid(uuid: UUID): String {
        val full = uuid.toString().uppercase()
        return if (full.startsWith("0000") && full.endsWith("-0000-1000-8000-00805F9B34FB")) {
            "0x" + full.substring(4, 8)
        } else {
            full.take(8) + "…"
        }
    }

    private fun appendLog(line: String) {
        _gattDebug.update { info ->
            info.copy(recentLogs = (listOf(line) + info.recentLogs).take(16))
        }
    }

    companion object {
        private const val BACKOFF_MS = 5 * 60 * 1000L
    }
}
