package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import com.example.ui.theme.AppIcons
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.BleDeviceInfo
import com.example.data.ConnectionState
import com.example.data.ObdPid
import com.example.data.PollingClass
import com.example.data.PollingIntervals
import com.example.ui.MainUiState
import com.example.ui.components.SignalBars
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AdapterScreen(
    state: MainUiState,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnect: (String, String) -> Unit,
    onDisconnect: () -> Unit,
    onStartPidVerification: () -> Unit,
    onClearPidBackoff: () -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetPollingIntervals: (PollingIntervals) -> Unit,
    onSetPidPollingClass: (ObdPid, PollingClass) -> Unit,
    onResetPidPollingOverrides: () -> Unit,
    onClearSavedDevice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }

    val requiredPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val hasBlePermissions = {
        val core = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        core.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val coreGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            grants[Manifest.permission.BLUETOOTH_SCAN] == true &&
                grants[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        }
        if (coreGranted) {
            permissionDeniedMsg = null
            onStartScan()
        } else {
            permissionDeniedMsg = "Permessi Bluetooth necessari per rilevare Nexas Nexlink."
        }
    }

    val isScanning = state.connectionState is ConnectionState.Scanning
    val isConnected = state.connectionState is ConnectionState.Connected

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Nexas Nexlink BLE",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Scansione e diagnostica GATT ELM327",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    connectionState = state.connectionState,
                    isSimulationMode = state.telemetry.isSimulationMode
                )
            }
        }

        // Scan / Disconnect Controls
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (isScanning) {
                            onStopScan()
                        } else if (hasBlePermissions()) {
                            permissionDeniedMsg = null
                            onStartScan()
                        } else {
                            permissionLauncher.launch(requiredPermissions)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ble_scan_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Ferma scansione")
                    } else {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Scansiona BLE")
                    }
                }

                if (isConnected || state.connectionState is ConnectionState.Connecting || state.connectionState is ConnectionState.Initializing) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ble_disconnect_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.7f))
                    ) {
                        Icon(
                            AppIcons.LinkOff,
                            contentDescription = "Disconnetti",
                            tint = CrimsonDanger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Disconnetti", color = CrimsonDanger)
                    }
                }
            }
        }

        if (permissionDeniedMsg != null) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonDanger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = permissionDeniedMsg ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrimsonDanger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (state.connectionState is ConnectionState.Error) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonDanger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = state.connectionState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrimsonDanger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Saved Adapter Quick-Connect Card
        val savedAddr = state.config.savedDeviceAddress
        if (savedAddr != null && !isConnected) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                AppIcons.BluetoothConnected,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.config.savedDeviceName ?: "Nexlink BLE",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = savedAddr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                if (hasBlePermissions()) {
                                    onConnect(savedAddr, state.config.savedDeviceName ?: "Nexlink BLE")
                                } else {
                                    permissionLauncher.launch(requiredPermissions)
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Collega")
                        }
                        IconButton(onClick = onClearSavedDevice) {
                            Icon(
                                AppIcons.DeleteOutline,
                                contentDescription = "Dimentica adattatore",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Discovered BLE Devices List
        item {
            Text(
                text = "DISPOSITIVI BLE RILEVATI (${state.discoveredDevices.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            )
        }

        if (state.discoveredDevices.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.BluetoothSearching,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isScanning) "Ricerca adattatori OBD2 nelle vicinanze…" else "Collega il Nexas Nexlink alla presa OBD2 e avvia la scansione.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.discoveredDevices, key = { it.address }) { device ->
                DeviceRow(
                    device = device,
                    isConnected = (state.connectionState as? ConnectionState.Connected)?.address == device.address,
                    onClick = { onConnect(device.address, device.name) },
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }

        // 3-tier configurable BLE Polling Settings
        item {
            PollingIntervalsCard(
                state = state,
                onSetAutoReconnect = onSetAutoReconnect,
                onSetPollingIntervals = onSetPollingIntervals,
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }

        // Full PID compatibility verification & per-PID class overrides
        item {
            PidClassAndVerificationCard(
                state = state,
                onStartPidVerification = onStartPidVerification,
                onClearPidBackoff = onClearPidBackoff,
                onSetPidPollingClass = onSetPidPollingClass,
                onResetPidPollingOverrides = onResetPidPollingOverrides,
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }

        // GATT Inspector & AT Console Log
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "DIAGNOSTICA GATT & CONSOLE AT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("HDR: ${state.gattDebug.activeHeader}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                        Text("LAT: ${state.gattDebug.avgLatencyMs}ms", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Text(
                            if (state.gattDebug.isPollingIdle) "IDLE" else "RX: ${state.gattDebug.notifyUuid}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = EmeraldLive
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (state.gattDebug.recentLogs.isEmpty()) {
                                Text(
                                    text = "Nessun traffico AT ancora registrato.",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                state.gattDebug.recentLogs.take(8).forEach { line ->
                                    Text(
                                        text = line,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun DeviceRow(
    device: BleDeviceInfo,
    isConnected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("ble_device_${device.address}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isConnected || device.isLikelyObd) 1.5.dp else 1.dp,
            color = when {
                isConnected -> EmeraldLive
                device.isLikelyObd -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (device.isLikelyObd) {
                        Text(
                            text = "OBD2",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${device.address} · ${device.rssi} dBm",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            SignalBars(rssi = device.rssi)
        }
    }
}
