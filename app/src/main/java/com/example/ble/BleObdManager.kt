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
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Fair, header-aware BLE GATT OBD2 scheduler tuned for ELM327 BLE adapters on Mazda MX-5 ND.
 *
 * Key properties:
 * - Polls ONLY the PIDs currently displayed on the active screen (AA or foreground phone app).
 * - Picks the MOST OVERDUE due PID within the active CAN header (prevents wheel/list starvation).
 * - Enforces a cross-header starvation cap so 7E0 (e.g. VEHICLE_SPEED) never freezes behind 760/720.
 * - Verifies ATSH header switches returned OK before committing currentHeader.
 * - Drains residual bytes after timeouts to avoid cross-PID response contamination.
 * - Short 45s live backoff (PidStatus.PAUSED) with automatic recovery; 5m on explicit VERIFY N/D.
 * - Writes structured session logs via [SessionLogger] for field debugging.
 */
@SuppressLint("MissingPermission")
class BleObdManager(
    private val context: Context,
    private val sessionLogger: SessionLogger,
    private val onPidValue: (ObdPid, Float, Long) -> Unit,
    private val onPidStatus: (ObdPid, PidStatus, Long?) -> Unit,
    private val getActiveDisplayedPids: () -> List<ObdPid>,
    private val isPollingAllowed: () -> Boolean,
    private val getPollingIntervalMs: (ObdPid) -> Long,
    private val getMinCommandGapMs: () -> Long,
    private val getUseGenericOilPid: () -> Boolean,
    private val getFastPollingEnabled: () -> Boolean = { false },
    private val getSessionSummaryHeader: () -> String = { "" },
    private val onSessionDisconnect: (deviceName: String, isManual: Boolean) -> Unit = { _, _ -> }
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
    private val lastSuccessMs = ConcurrentHashMap<ObdPid, Long>()
    private val lastParsedValue = ConcurrentHashMap<ObdPid, Float>()
    private val loggedFirstSample = ConcurrentHashMap.newKeySet<ObdPid>()
    private val pidStats = ConcurrentHashMap<ObdPid, PidPollStats>()

    private data class PidPollStats(
        var ok: Int = 0,
        var err: Int = 0,
        var totalLatencyMs: Long = 0L,
        var maxOverdueMs: Long = 0L
    )

    @Volatile
    private var verifyRequested: Boolean = false
    @Volatile
    private var hadTimeoutOnLastCommand: Boolean = false

    private var activeGatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null
    private var currentDeviceName: String = ""
    private var currentDeviceAddress: String = ""
    private var currentHeader: String = ""
    private var rollingLatencyMs: Long = 0L
    private var lastSummaryLogMs: Long = 0L
    private var lastLoggedActivePids: List<ObdPid> = emptyList()
    private var lastFastPollingApplied: Boolean? = null
    private var trailingCountSupported: Boolean = true
    private var multiPidUnsupported: Boolean = false
    private var loggedFirstMultiPid: Boolean = false

    private var scanJob: Job? = null
    private var pollingJob: Job? = null
    private var isScanning = false
    private val wasConnectedSession = AtomicBoolean(false)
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
            appendLog("ERR scan BLE codice $errorCode", category = "SCAN")
            isScanning = false
            _connectionState.value = ConnectionState.Error("Errore scansione BLE ($errorCode)")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog("GATT status=$status, stato=$newState", category = "GATT")
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    appendLog("Connesso GATT a $currentDeviceName", category = "GATT")
                    _connectionState.value = ConnectionState.Initializing(currentDeviceName)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        gatt.requestMtu(185)
                    } else {
                        gatt.discoverServices()
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    val droppedName = currentDeviceName
                    val hadSession = wasConnectedSession.getAndSet(false)
                    val wasManual = manualDisconnect
                    val reason = if (wasManual) "manual" else "unexpected_gatt_status_$status"
                    appendLog("Disconnesso da $droppedName ($reason)", category = "GATT")
                    sessionLogger.endSession(reason)
                    stopPolling()
                    cleanupGatt()
                    _connectionState.value = ConnectionState.Disconnected
                    if (hadSession && !wasManual) {
                        onSessionDisconnect(droppedName, false)
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            _gattDebug.update { it.copy(mtu = mtu) }
            appendLog("MTU negoziato: $mtu (status=$status)", category = "GATT")
            gatt.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog("Scoperta servizi fallita: $status", category = "GATT")
                _connectionState.value = ConnectionState.Error("Servizi GATT non trovati")
                return
            }

            val pair = findSerialCharacteristics(gatt)
            if (pair == null) {
                appendLog("Nessuna coppia Write/Notify trovata!", category = "GATT")
                _connectionState.value = ConnectionState.Error("Profilo seriale BLE non supportato")
                disconnect(notifyUser = false, reason = "no_uart")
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
            appendLog(
                "UART trovato: svc=${shortUuid(serviceUuid)} TX=${shortUuid(writer.uuid)} RX=${shortUuid(notifier.uuid)}",
                category = "GATT"
            )

            scope.launch {
                val enabled = enableNotifications(gatt, notifier)
                if (enabled) {
                    startElmSession()
                } else {
                    appendLog("Impossibile attivare notifiche RX", category = "GATT")
                    _connectionState.value = ConnectionState.Error("Notifiche GATT non abilitate")
                    disconnect(notifyUser = false, reason = "rx_notify_failed")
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
        appendLog("Avvio scansione BLE...", category = "SCAN")

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, scanCallback)
        }.onFailure {
            isScanning = false
            _connectionState.value = ConnectionState.Error("Permessi Bluetooth mancanti")
            appendLog("ERR avvio scan: ${it.message}", category = "SCAN")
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
            appendLog("Scansione terminata", category = "SCAN")
        }
    }

    fun connect(address: String, displayName: String) {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _connectionState.value = ConnectionState.Error("Attiva il Bluetooth per connetterti")
            return
        }
        stopScan()
        disconnect(notifyUser = false, reason = "reconnect_reset")

        resetSchedulerCaches()
        manualDisconnect = false
        wasConnectedSession.set(false)
        hadTimeoutOnLastCommand = false
        currentDeviceAddress = address
        currentDeviceName = displayName.ifBlank { "Adattatore BLE" }
        currentHeader = ""
        lastLoggedActivePids = emptyList()
        sessionLogger.startSession(currentDeviceName, address, getSessionSummaryHeader())
        _connectionState.value = ConnectionState.Connecting(currentDeviceName)
        appendLog("Connessione a $currentDeviceName ($address)...", category = "GATT")

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            sessionLogger.endSession("invalid_mac")
            _connectionState.value = ConnectionState.Error("Indirizzo MAC non valido")
            return
        }

        activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, gattCallback)
        }
    }

    fun disconnect(notifyUser: Boolean = true, reason: String = "manual") {
        val hadSession = wasConnectedSession.getAndSet(false)
        val droppedName = currentDeviceName.ifBlank { "Adattatore BLE" }
        manualDisconnect = true
        verifyRequested = false
        stopPolling()
        pendingResponse?.cancel()
        pendingResponse = null
        notifyDescriptorReady?.cancel()
        notifyDescriptorReady = null
        currentHeader = ""
        hadTimeoutOnLastCommand = false
        resetSchedulerCaches()
        cleanupGatt()
        _gattDebug.update {
            it.copy(
                isPollingIdle = false,
                isVerifyingPids = false,
                avgLatencyMs = 0L,
                pausedCount = 0
            )
        }
        _connectionState.value = ConnectionState.Disconnected
        if (hadSession || reason == "manual" || reason == "car_session_end") {
            sessionLogger.endSession(reason)
        }
        if (notifyUser && hadSession) {
            onSessionDisconnect(droppedName, true)
        }
    }

    fun requestPidVerification() {
        if (_connectionState.value !is ConnectionState.Connected) {
            appendLog("Connetti l'adattatore OBD2 prima di verificare i PID", category = "VERIFY")
            return
        }
        clearBackoff()
        verifyRequested = true
        appendLog("Richiesta verifica completa PID su auto...", category = "VERIFY")
    }

    fun clearBackoff() {
        consecutiveFailures.clear()
        backoffUntilMs.clear()
        nextDueMs.clear()
        _gattDebug.update { it.copy(pausedCount = 0) }
        sessionLogger.logEvent("BACKOFF", "Reset manuale pause/backoff")
    }

    fun logLayoutChange(pageName: String, activePids: List<ObdPid>) {
        if (activeGatt != null) {
            sessionLogger.logEvent(
                "LAYOUT",
                "page=$pageName active=[${activePids.joinToString(",") { "${it.shortLabel}:${it.header ?: "AT"}" }}]"
            )
        }
    }

    private fun resetSchedulerCaches() {
        nextDueMs.clear()
        consecutiveFailures.clear()
        backoffUntilMs.clear()
        lastSuccessMs.clear()
        lastParsedValue.clear()
        loggedFirstSample.clear()
        pidStats.clear()
        rollingLatencyMs = 0L
        lastSummaryLogMs = 0L
        lastFastPollingApplied = null
        trailingCountSupported = true
        multiPidUnsupported = false
        loggedFirstMultiPid = false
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
            val waiter = pendingResponse ?: return
            responseBuffer.append(chunk)
            if (responseBuffer.contains('>')) {
                val complete = responseBuffer.toString()
                responseBuffer.clear()
                waiter.complete(complete)
            }
        }
    }

    private suspend fun sendCommand(command: String, timeoutMs: Long = 1200L): Pair<String?, Long> {
        val gatt = activeGatt ?: return null to 0L
        val writer = writeCharacteristic ?: return null to 0L

        if (hadTimeoutOnLastCommand) {
            // Brief quiet window so any late bytes / prompt from the timed-out frame are discarded.
            hadTimeoutOnLastCommand = false
            delay(70L)
        }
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
            sessionLogger.logEvent("TX_ERR", "writeCharacteristic failed cmd=$command")
            return null to 0L
        }
        val resp = withTimeoutOrNull(timeoutMs) { deferred.await() }.also {
            pendingResponse = null
        }
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        if (resp == null) {
            hadTimeoutOnLastCommand = true
            synchronized(responseBuffer) { responseBuffer.clear() }
        } else {
            rollingLatencyMs = if (rollingLatencyMs == 0L) elapsed else (rollingLatencyMs * 4 + elapsed) / 5
            _gattDebug.update { it.copy(avgLatencyMs = rollingLatencyMs) }
        }
        return resp to elapsed
    }

    private fun isAtOk(raw: String?): Boolean {
        if (raw == null) return false
        val upper = raw.uppercase(Locale.US)
        if (upper.contains("ERROR") || upper.contains("UNABLE") || upper.contains("?")) return false
        return upper.contains("OK")
    }

    /**
     * Verifies ATSH switch succeeded before updating [currentHeader].
     * On failure, resets currentHeader to "" so the next command retries cleanly.
     */
    private suspend fun ensureHeader(targetHeader: String?): Boolean {
        if (targetHeader == null || targetHeader == currentHeader) return true

        val (res, elapsed) = sendCommand("ATSH$targetHeader", HEADER_TIMEOUT_MS)
        if (isAtOk(res)) {
            currentHeader = targetHeader
            _gattDebug.update { it.copy(activeHeader = targetHeader) }
            sessionLogger.logEvent("HDR", "ATSH$targetHeader OK (${elapsed}ms)")
            return true
        }

        // One retry resetting CAN receive address filter first
        val (craRes, craMs) = sendCommand("ATCRA", 700L)
        val (retryRes, retryMs) = sendCommand("ATSH$targetHeader", HEADER_TIMEOUT_MS)
        if (isAtOk(retryRes)) {
            currentHeader = targetHeader
            _gattDebug.update { it.copy(activeHeader = targetHeader) }
            sessionLogger.logEvent("HDR", "ATSH$targetHeader OK dopo ATCRA (${craMs + retryMs}ms)")
            return true
        }

        currentHeader = ""
        _gattDebug.update { it.copy(activeHeader = "ERR") }
        appendLog(
            "ERR ATSH$targetHeader: ${cleanLog(res)} / retry=${cleanLog(retryRes)} (cra=${cleanLog(craRes)})",
            category = "HDR"
        )
        return false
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
                "ATAT1" to 1000L, // Adaptive timing (safe for BLE ELM327 + slow ECUs)
                "ATCRA" to 900L,  // Clear any residual CAN receive filter
                "ATSP6" to 2200L  // ISO 15765-4 CAN 11-bit 500kbps (Mazda HS-CAN)
            )
            for ((cmd, timeout) in initSequence) {
                if (!isActive) return@launch
                val (res, elapsed) = sendCommand(cmd, timeout)
                appendLog("> $cmd < ${cleanLog(res)} (${elapsed}ms)", category = "INIT")
                delay(100L)
            }

            wasConnectedSession.set(true)
            lastSummaryLogMs = System.currentTimeMillis()
            _connectionState.value = ConnectionState.Connected(currentDeviceName, currentDeviceAddress)
            appendLog("MiatAA pronto — scheduler equo attivo", category = "INIT")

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
                if (activePids != lastLoggedActivePids) {
                    val previousSet = lastLoggedActivePids.toSet()
                    activePids.forEach { pid ->
                        if (pid !in previousSet) {
                            // Clear stale schedule so re-activated PIDs poll immediately and don't spike maxOv
                            nextDueMs.remove(pid)
                        }
                    }
                    lastLoggedActivePids = activePids
                    sessionLogger.logEvent(
                        "ACTIVE",
                        "[${activePids.joinToString(",") { "${it.shortLabel}:${it.header ?: "AT"}@${getPollingIntervalMs(it)}ms" }}]"
                    )
                }

                _gattDebug.update { it.copy(isPollingIdle = false) }
                val now = System.currentTimeMillis()

                // Live mid-session toggle for fast polling optimization
                val fastOpt = getFastPollingEnabled()
                if (fastOpt != lastFastPollingApplied) {
                    applyFastPollingMode(fastOpt, activePids, now)
                }

                // Update paused counter accurately
                val pausedCount = activePids.count { (backoffUntilMs[it] ?: 0L) > now }
                if (_gattDebug.value.pausedCount != pausedCount) {
                    _gattDebug.update { it.copy(pausedCount = pausedCount) }
                }

                if (now - lastSummaryLogMs >= SUMMARY_INTERVAL_MS) {
                    lastSummaryLogMs = now
                    logPeriodicSummary(activePids, now)
                }

                // Pick only PIDs that are both due AND not in backoff
                val duePids = activePids.filter { pid ->
                    val due = nextDueMs[pid] ?: 0L
                    val backoff = backoffUntilMs[pid] ?: 0L
                    now >= due && now >= backoff
                }

                if (duePids.isEmpty()) {
                    val nextWake = activePids.minOfOrNull { pid ->
                        maxOf(nextDueMs[pid] ?: 0L, backoffUntilMs[pid] ?: 0L)
                    } ?: (now + 250L)
                    val waitMs = (nextWake - now).coerceIn(20L, 500L)
                    delay(waitMs)
                    continue
                }

                val chosen = pickNextFairPid(duePids, now)
                val dueTime = nextDueMs[chosen] ?: 0L
                val backoffTime = backoffUntilMs[chosen] ?: 0L
                val effectiveDue = maxOf(dueTime, backoffTime)
                if (dueTime > 0L && now > effectiveDue) {
                    val overdue = now - effectiveDue
                    val stats = pidStats.getOrPut(chosen) { PidPollStats() }
                    if (overdue > stats.maxOverdueMs) stats.maxOverdueMs = overdue
                }

                if (fastOpt && !multiPidUnsupported && isBatchableMode01(chosen)) {
                    val batch = buildMode01Batch(chosen, activePids, now)
                    if (batch.size >= 2) {
                        pollMode01Batch(batch)
                    } else {
                        pollSinglePid(chosen, isVerification = false, useFastOpt = true)
                    }
                } else {
                    pollSinglePid(chosen, isVerification = false, useFastOpt = fastOpt)
                }

                val gapMs = if (fastOpt) {
                    minOf(getMinCommandGapMs(), 20L).coerceIn(10L, 250L)
                } else {
                    getMinCommandGapMs().coerceIn(25L, 250L)
                }
                delay(gapMs)
            }
        }
    }

    private suspend fun applyFastPollingMode(enabled: Boolean, activePids: List<ObdPid>, now: Long) {
        val wasMidSession = lastFastPollingApplied != null
        if (wasMidSession) {
            logPeriodicSummary(activePids, now)
            pidStats.clear()
            lastSummaryLogMs = now
        }
        lastFastPollingApplied = enabled
        if (enabled) {
            trailingCountSupported = true
            multiPidUnsupported = false
            loggedFirstMultiPid = false
            val (r1, t1) = sendCommand("ATAT2", 1000L)
            delay(40L)
            val (r2, t2) = sendCommand("ATST19", 1000L)
            delay(40L)
            val effGap = minOf(getMinCommandGapMs(), 20L).coerceIn(10L, 250L)
            appendLog(
                "fastPolling=ON | ATAT2=${cleanLog(r1)} (${t1}ms) ATST19=${cleanLog(r2)} (${t2}ms) gap=${effGap}ms",
                category = "OPT"
            )
        } else if (wasMidSession) {
            val (r1, t1) = sendCommand("ATAT1", 1000L)
            delay(40L)
            val (r2, t2) = sendCommand("ATST32", 1000L)
            delay(40L)
            val effGap = getMinCommandGapMs().coerceIn(25L, 250L)
            appendLog(
                "fastPolling=OFF | ATAT1=${cleanLog(r1)} (${t1}ms) ATST32=${cleanLog(r2)} (${t2}ms) gap=${effGap}ms",
                category = "OPT"
            )
        } else {
            sessionLogger.logEvent("OPT", "fastPolling=OFF (default)")
        }
    }

    private fun isBatchableMode01(pid: ObdPid): Boolean =
        pid.header == "7E0" && pid.command.startsWith("01") && pid.command.length == 4

    private fun buildMode01Batch(chosen: ObdPid, activePids: List<ObdPid>, now: Long): List<ObdPid> {
        val extras = activePids.filter { pid ->
            pid != chosen &&
                isBatchableMode01(pid) &&
                (backoffUntilMs[pid] ?: 0L) <= now &&
                now >= (nextDueMs[pid] ?: 0L) - 80L
        }.sortedBy { nextDueMs[it] ?: 0L }
        return (listOf(chosen) + extras).take(6)
    }

    private suspend fun pollMode01Batch(batch: List<ObdPid>) {
        val headerReady = ensureHeader("7E0")
        val baseCmd = "01" + batch.joinToString("") { it.command.substring(2, 4) }
        var sentCmd = if (trailingCountSupported) "${baseCmd}1" else baseCmd

        if (!headerReady) {
            val finishedAt = System.currentTimeMillis()
            batch.forEach { pid ->
                val intervalMs = getPollingIntervalMs(pid).coerceAtLeast(100L)
                nextDueMs[pid] = finishedAt + intervalMs
                pidStats.getOrPut(pid) { PidPollStats() }.err++
            }
            return
        }

        var (raw, elapsed) = sendCommand(sentCmd, 1000L)
        if (trailingCountSupported && isTrailingCountRejected(raw)) {
            val (retryRaw, retryElapsed) = sendCommand(baseCmd, 1000L)
            val retryParsed = retryRaw?.let { ObdPidParser.parseMode01MultiResponse(it, batch) }.orEmpty()
            if (retryParsed.isNotEmpty()) {
                trailingCountSupported = false
                appendLog(
                    "trailingCount=OFF (multiPid OK senza '1', prima raw=\"${cleanLog(raw)}\")",
                    category = "OPT"
                )
            }
            raw = retryRaw
            elapsed = retryElapsed
            sentCmd = baseCmd
        }

        val finishedAt = System.currentTimeMillis()
        val parsedMap = raw?.let { ObdPidParser.parseMode01MultiResponse(it, batch) }.orEmpty()

        if (parsedMap.isEmpty()) {
            multiPidUnsupported = true
            appendLog(
                "multiPid=OFF (fallback singoli; cmd=$sentCmd raw=\"${cleanLog(raw)}\" ${elapsed}ms)",
                category = "OPT"
            )
            // Immediately retry the primary PID individually so we don't drop a cycle
            pollSinglePid(batch.first(), isVerification = false, useFastOpt = true)
            return
        }

        if (!loggedFirstMultiPid) {
            loggedFirstMultiPid = true
            appendLog(
                "multiPid OK ($sentCmd) ${parsedMap.size}/${batch.size} PID raw=\"${cleanLog(raw)}\" (${elapsed}ms)",
                category = "OPT"
            )
        }

        batch.forEach { pid ->
            val intervalMs = getPollingIntervalMs(pid).coerceAtLeast(100L)
            nextDueMs[pid] = finishedAt + intervalMs
            val stats = pidStats.getOrPut(pid) { PidPollStats() }
            val value = parsedMap[pid]
            if (value != null) {
                consecutiveFailures[pid] = 0
                backoffUntilMs.remove(pid)
                lastSuccessMs[pid] = finishedAt
                lastParsedValue[pid] = value
                stats.ok++
                if (elapsed > 0L) stats.totalLatencyMs += elapsed
                onPidStatus(pid, PidStatus.SUPPORTED, null)
                onPidValue(pid, value, finishedAt)
                if (loggedFirstSample.add(pid)) {
                    sessionLogger.logEvent(
                        "FIRST",
                        "${pid.shortLabel} ($sentCmd hdr=7E0) = ${String.format(Locale.US, "%.2f", value)} (${elapsed}ms)"
                    )
                }
            } else {
                stats.err++
            }
        }
    }

    private fun isTrailingCountRejected(raw: String?): Boolean {
        if (raw == null) return false
        val upper = raw.uppercase(Locale.US)
        return upper.contains("?") || upper.contains("ERROR") || upper.contains("NO DATA") || upper.contains("NODATA")
    }

    /**
     * Picks the MOST OVERDUE PID within the active header to avoid starving the last PID in list order,
     * while enforcing a cross-header starvation cap so PIDs on another ECU (e.g. 7E0 VEHICLE_SPEED
     * alongside 760 wheels or 720 TPMS) always get serviced promptly.
     */
    private fun pickNextFairPid(duePids: List<ObdPid>, now: Long): ObdPid {
        val mostOverdue = duePids.minByOrNull { nextDueMs[it] ?: 0L } ?: duePids.first()
        val mostOverdueAgeMs = if ((nextDueMs[mostOverdue] ?: 0L) == 0L) {
            Long.MAX_VALUE
        } else {
            now - (nextDueMs[mostOverdue] ?: now)
        }

        // Always prioritize unpolled PIDs or headerless AT commands that are most overdue
        if (mostOverdue.header == null || mostOverdueAgeMs == Long.MAX_VALUE) {
            return mostOverdue
        }

        // Cross-header starvation cap: switch header if another ECU PID waited >= max(2x interval, 2s)
        val starvationCapMs = maxOf(getPollingIntervalMs(mostOverdue) * 2L, 2000L)
        if (mostOverdue.header != currentHeader && mostOverdueAgeMs >= starvationCapMs) {
            return mostOverdue
        }

        val sameHeaderDue = duePids.filter { it.header == currentHeader }
        if (sameHeaderDue.isNotEmpty()) {
            return sameHeaderDue.minByOrNull { nextDueMs[it] ?: 0L } ?: mostOverdue
        }

        val headerlessDue = duePids.filter { it.header == null }
        if (headerlessDue.isNotEmpty()) {
            return headerlessDue.minByOrNull { nextDueMs[it] ?: 0L } ?: mostOverdue
        }

        return mostOverdue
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
        sessionLogger.logEvent("VERIFY", "Avvio verifica ${ordered.size} PID")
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
        appendLog("Verifica completata: $okCount/${ordered.size} PID OK", category = "VERIFY")
        _gattDebug.update { it.copy(isVerifyingPids = false) }
    }

    private suspend fun pollSinglePid(
        pid: ObdPid,
        isVerification: Boolean,
        useFastOpt: Boolean = false
    ): Boolean {
        val headerReady = ensureHeader(pid.header)
        val useGenericOil = getUseGenericOilPid()
        val baseCmd = if (pid == ObdPid.OIL_TEMP && useGenericOil) "015C" else pid.command
        val appendCount = useFastOpt && trailingCountSupported && pid.header != null && !isVerification
        var cmd = if (appendCount) "${baseCmd}1" else baseCmd
        val timeoutMs = when {
            useFastOpt -> 900L
            pid.header == "720" || pid.header == "760" -> 1200L
            else -> 1000L
        }

        var raw: String?
        var elapsed: Long
        if (headerReady) {
            val pair = sendCommand(cmd, timeoutMs)
            raw = pair.first
            elapsed = pair.second
            if (appendCount && isTrailingCountRejected(raw)) {
                val retry = sendCommand(baseCmd, timeoutMs)
                val retryParsed = retry.first?.let {
                    ObdPidParser.parseResponse(pid, it, oilUseGenericMode01 = useGenericOil)
                }
                if (retryParsed != null) {
                    trailingCountSupported = false
                    appendLog(
                        "trailingCount=OFF (${pid.shortLabel} OK senza '1', prima raw=\"${cleanLog(raw)}\")",
                        category = "OPT"
                    )
                }
                raw = retry.first
                elapsed = retry.second
                cmd = baseCmd
            }
        } else {
            raw = null
            elapsed = 0L
        }

        val finishedAt = System.currentTimeMillis()
        val parsed = if (raw != null) {
            ObdPidParser.parseResponse(pid, raw, oilUseGenericMode01 = useGenericOil)
        } else {
            null
        }

        // Schedule next poll relative to completion time so slow round-trips cannot starve later PIDs
        val intervalMs = getPollingIntervalMs(pid).coerceAtLeast(100L)
        nextDueMs[pid] = finishedAt + intervalMs

        val stats = pidStats.getOrPut(pid) { PidPollStats() }
        if (elapsed > 0L) stats.totalLatencyMs += elapsed

        if (parsed != null) {
            val wasPaused = (backoffUntilMs[pid] ?: 0L) > 0L
            consecutiveFailures[pid] = 0
            backoffUntilMs.remove(pid)
            lastSuccessMs[pid] = finishedAt
            lastParsedValue[pid] = parsed
            stats.ok++
            onPidStatus(pid, PidStatus.SUPPORTED, null)
            onPidValue(pid, parsed, finishedAt)

            if (isVerification) {
                appendLog(
                    "OK ${pid.shortLabel} ($cmd) = ${String.format(Locale.US, "%.2f", parsed)} raw=\"${cleanLog(raw)}\" (${elapsed}ms)",
                    category = "VERIFY"
                )
            } else {
                if (loggedFirstSample.add(pid)) {
                    sessionLogger.logEvent(
                        "FIRST",
                        "${pid.shortLabel} ($cmd hdr=${pid.header ?: "AT"}) = ${String.format(Locale.US, "%.2f", parsed)} raw=\"${cleanLog(raw)}\" (${elapsed}ms)"
                    )
                }
                if (wasPaused) {
                    appendLog("Ripristinato ${pid.shortLabel}", category = "BACKOFF")
                }
            }
            return true
        } else {
            stats.err++
            if (isVerification) {
                val until = finishedAt + VERIFY_BACKOFF_MS
                backoffUntilMs[pid] = until
                onPidStatus(pid, PidStatus.UNSUPPORTED, until)
                appendLog(
                    "N/D ${pid.shortLabel} ($cmd hdr=${pid.header ?: "AT"}) raw=\"${cleanLog(raw)}\" (${elapsed}ms)",
                    category = "VERIFY"
                )
            } else {
                val reasonTag = if (!headerReady) "header_err" else cleanLog(raw)
                val isExplicitUnsupported = headerReady && raw != null &&
                    ObdPidParser.isExplicitUnsupportedNegativeResponse(raw)
                if (isExplicitUnsupported) {
                    val until = finishedAt + UNSUPPORTED_BACKOFF_MS
                    backoffUntilMs[pid] = until
                    consecutiveFailures[pid] = 0
                    onPidStatus(pid, PidStatus.UNSUPPORTED, until)
                    appendLog(
                        "N/D ${pid.shortLabel} ($cmd hdr=${pid.header ?: "AT"} raw=\"$reasonTag\" — non supportato)",
                        category = "BACKOFF"
                    )
                } else {
                    val misses = (consecutiveFailures[pid] ?: 0) + 1
                    consecutiveFailures[pid] = misses
                    sessionLogger.logEvent(
                        "MISS",
                        "${pid.shortLabel} ($cmd hdr=${pid.header ?: "AT"}) #$misses raw=\"$reasonTag\" (${elapsed}ms)"
                    )
                    if (misses >= 3) {
                        val until = finishedAt + LIVE_BACKOFF_MS
                        backoffUntilMs[pid] = until
                        consecutiveFailures[pid] = 0
                        onPidStatus(pid, PidStatus.PAUSED, until)
                        appendLog("Pausa 45s ${pid.shortLabel} ($reasonTag x3)", category = "BACKOFF")
                    }
                }
            }
            return false
        }
    }

    private fun logPeriodicSummary(activePids: List<ObdPid>, now: Long) {
        val parts = activePids.map { pid ->
            val st = pidStats[pid]
            val ok = st?.ok ?: 0
            val err = st?.err ?: 0
            val total = ok + err
            val avgLat = if (total > 0) (st!!.totalLatencyMs / total) else 0L
            val maxOver = st?.maxOverdueMs ?: 0L
            val valStr = lastParsedValue[pid]?.let { String.format(Locale.US, "%.2f", it) } ?: "--"
            val ageStr = lastSuccessMs[pid]?.let { "${now - it}ms" } ?: "mai"
            val pauseLeft = ((backoffUntilMs[pid] ?: 0L) - now).coerceAtLeast(0L) / 1000L
            val pTag = if (pauseLeft > 0L) " PAUSA=${pauseLeft}s" else ""
            "${pid.shortLabel}(${pid.header ?: "AT"}):$valStr ok=$ok err=$err age=$ageStr lat=${avgLat}ms maxOv=${maxOver}ms$pTag"
        }
        sessionLogger.logEvent("STAT", "hdr=$currentHeader | " + parts.joinToString(" ; "))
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

    private fun appendLog(line: String, category: String = "BLE") {
        sessionLogger.logEvent(category, line)
        _gattDebug.update { info ->
            info.copy(recentLogs = (listOf(line) + info.recentLogs).take(20))
        }
    }

    companion object {
        private const val LIVE_BACKOFF_MS = 45_000L
        private const val VERIFY_BACKOFF_MS = 5 * 60 * 1000L
        private const val UNSUPPORTED_BACKOFF_MS = 30 * 60 * 1000L
        private const val HEADER_TIMEOUT_MS = 1000L
        private const val SUMMARY_INTERVAL_MS = 10_000L
    }
}
