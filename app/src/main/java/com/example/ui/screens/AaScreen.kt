package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.car.SensorHitTarget
import com.example.data.ConnectionState
import com.example.data.DashboardPage
import com.example.data.GraphLineStyle
import com.example.data.ObdPid
import com.example.data.ValuesGridLayout
import com.example.data.WheelMetric
import com.example.ui.MainUiState
import com.example.ui.components.CarDisplayPreviewCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AppIcons
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldLive

@Composable
fun AaScreen(
    state: MainUiState,
    onSelectPage: (DashboardPage) -> Unit,
    onSetShowHoodSensor: (Boolean) -> Unit,
    onSetTopViewHoodPid: (ObdPid) -> Unit,
    onSetShowIntakeTemp: (Boolean) -> Unit,
    onSetTopViewLeftMidPid: (ObdPid) -> Unit,
    onSetShowBatteryVoltage: (Boolean) -> Unit,
    onSetTopViewLeftBottomPid: (ObdPid) -> Unit,
    onToggleWheelMetric: (WheelMetric) -> Unit,
    onSelectValuesGridLayout: (ValuesGridLayout) -> Unit,
    onSetSlotPid: (Int, ObdPid) -> Unit,
    onSetGraphCount: (Int) -> Unit,
    onSetGraphPid: (Int, ObdPid) -> Unit,
    onSetGraphDynamicScale: (Boolean) -> Unit,
    onSetExpandIntoTopArea: (Boolean) -> Unit,
    onSetFastPollingOptimization: (Boolean) -> Unit,
    onSaveSensorScale: (ObdPid, Float, Float, GraphLineStyle?, Boolean) -> Unit,
    onToggleSimulation: () -> Unit,
    onResetPeaks: () -> Unit,
    onConnectSaved: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenBleTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    val snap = state.telemetry
    var showLayoutOptions by remember { mutableStateOf(false) }
    var activeHitTarget by remember { mutableStateOf<SensorHitTarget?>(null) }

    val isConnected = state.connectionState is ConnectionState.Connected
    val isBusy = state.connectionState is ConnectionState.Connecting ||
        state.connectionState is ConnectionState.Initializing ||
        state.connectionState is ConnectionState.Scanning

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header with prominent BLE status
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
                        text = "MiatAA",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "MX-5 ND2 · ${cfg.activeDisplayedPids().size} PID attivi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    connectionState = state.connectionState,
                    isSimulationMode = snap.isSimulationMode,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenBleTab() }
                )
            }
        }

        // Prominent BLE connection banner
        item {
            val statusColor = when {
                snap.isSimulationMode -> AmberWarn
                isConnected -> EmeraldLive
                state.connectionState is ConnectionState.Error -> CrimsonDanger
                isBusy -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
            val titleText = when (val conn = state.connectionState) {
                is ConnectionState.Connected -> "BLE connesso · ${conn.deviceName}"
                is ConnectionState.Connecting -> "Connessione a ${conn.deviceName}..."
                is ConnectionState.Initializing -> "Inizializzazione ${conn.deviceName}..."
                is ConnectionState.Scanning -> "Scansione BLE in corso..."
                is ConnectionState.Error -> conn.message
                else -> if (cfg.savedDeviceAddress != null) "Adattatore pronto: ${cfg.savedDeviceName ?: cfg.savedDeviceAddress}" else "Nessun adattatore BLE abbinato"
            }
            val subtitleText = when {
                snap.isSimulationMode -> "Simulazione connessione attiva (dati fittizi · ${state.carDisplayInfo.effectiveVisibleWidth}×${state.carDisplayInfo.effectiveVisibleHeight})"
                isConnected -> "Latenza media ${state.gattDebug.avgLatencyMs} ms · ${String.format(java.util.Locale.US, "%.1f", snap.hz)} camp/s"
                cfg.savedDeviceAddress != null -> "Tocca per connettere o aprire la scheda BLE"
                else -> "Configura l'adattatore OBD2 BLE in Impostazioni"
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .clickable {
                        if (cfg.savedDeviceAddress == null) onOpenSettingsTab()
                        else onOpenBleTab()
                    }
                    .testTag("aa_ble_status_card"),
                shape = RoundedCornerShape(16.dp),
                color = statusColor.copy(alpha = if (isConnected || snap.isSimulationMode) 0.12f else 0.08f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isConnected || isBusy) {
                        OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier.heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.6f))
                        ) {
                            Text("Stop", color = CrimsonDanger)
                        }
                    } else if (cfg.savedDeviceAddress != null) {
                        Button(
                            onClick = onConnectSaved,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Collega")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onOpenSettingsTab,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Configura")
                        }
                    }
                }
            }
        }

        // Interactive live preview matching real AA surface / visibleArea
        item {
            CarDisplayPreviewCard(
                config = cfg,
                snapshot = snap,
                connectionState = state.connectionState,
                carDisplayInfo = state.carDisplayInfo,
                onEditLayout = { showLayoutOptions = true },
                onSensorTap = { target -> activeHitTarget = target },
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }

        // Quick action row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleSimulation,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("toggle_simulation_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (snap.isSimulationMode) AmberWarn else MaterialTheme.colorScheme.outline
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (snap.isSimulationMode) AmberWarn else MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = if (snap.isSimulationMode) AppIcons.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (snap.isSimulationMode) "Ferma demo" else "Simula connessione",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onResetPeaks,
                    modifier = Modifier.testTag("reset_peaks_button")
                ) {
                    Icon(
                        imageVector = AppIcons.RestartAlt,
                        contentDescription = "Azzera picchi",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Full-width 3-button layout switcher
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "LAYOUT SU ANDROID AUTO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardPage.entries.forEach { page ->
                        val selected = cfg.activePage == page
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { onSelectPage(page) }
                                .testTag("page_chip_${page.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = page.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expand into Android Auto top overlay strip option
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSetExpandIntoTopArea(!cfg.expandIntoTopArea) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("expand_top_area_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Espandi in area superiore",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sfrutta la fascia alta riservata ad Android Auto; le frecce < > o le notifiche possono sovrapporsi temporaneamente.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = cfg.expandIntoTopArea,
                        onCheckedChange = onSetExpandIntoTopArea,
                        modifier = Modifier.testTag("expand_top_area_switch")
                    )
                }
            }
        }

        // Live mid-session fast polling optimization toggle (for clean before/after log testing)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (cfg.fastPollingOptimization) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSetFastPollingOptimization(!cfg.fastPollingOptimization) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("fast_polling_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ottimizzazione polling (test)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Attiva multi-PID Mode 01, risposta attesa '1', ATAT2/ATST19 e gap 20 ms. Attivabile in diretta: viene registrata nel log con fallback automatico.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = cfg.fastPollingOptimization,
                        onCheckedChange = onSetFastPollingOptimization,
                        modifier = Modifier.testTag("fast_polling_switch")
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showLayoutOptions) {
        LayoutOptionsDialog(
            config = cfg,
            onSetShowHoodSensor = onSetShowHoodSensor,
            onSetShowIntakeTemp = onSetShowIntakeTemp,
            onSetShowBatteryVoltage = onSetShowBatteryVoltage,
            onToggleWheelMetric = onToggleWheelMetric,
            onSelectValuesGridLayout = onSelectValuesGridLayout,
            onSetGraphCount = onSetGraphCount,
            onSetGraphDynamicScale = onSetGraphDynamicScale,
            onDismiss = { showLayoutOptions = false }
        )
    }

    when (val target = activeHitTarget) {
        null -> Unit

        SensorHitTarget.Hood -> {
            SensorPickerDialog(
                title = "Sensore sul cofano",
                selectedPid = cfg.topViewHoodPid,
                config = cfg,
                showScaleFields = false,
                onDismiss = { activeHitTarget = null },
                onSelect = { pid ->
                    onSetTopViewHoodPid(pid)
                    activeHitTarget = null
                }
            )
        }

        SensorHitTarget.IntakeTemp -> {
            SensorPickerDialog(
                title = "Sensore destra (alto)",
                selectedPid = cfg.topViewLeftMidPid,
                config = cfg,
                showScaleFields = false,
                onDismiss = { activeHitTarget = null },
                onSelect = { pid ->
                    onSetTopViewLeftMidPid(pid)
                    activeHitTarget = null
                }
            )
        }

        SensorHitTarget.BatteryVoltage -> {
            SensorPickerDialog(
                title = "Sensore destra (basso)",
                selectedPid = cfg.topViewLeftBottomPid,
                config = cfg,
                showScaleFields = false,
                onDismiss = { activeHitTarget = null },
                onSelect = { pid ->
                    onSetTopViewLeftBottomPid(pid)
                    activeHitTarget = null
                }
            )
        }

        is SensorHitTarget.Wheel -> {
            TopViewWheelDialog(
                config = cfg,
                onToggleWheelMetric = onToggleWheelMetric,
                onDismiss = { activeHitTarget = null }
            )
        }

        is SensorHitTarget.ValueSlot -> {
            val slotIdx = target.slotIndex
            val current = cfg.slotFor(slotIdx).pid
            SensorPickerDialog(
                title = "Sensore Slot ${slotIdx + 1}",
                selectedPid = current,
                config = cfg,
                showScaleFields = false,
                onDismiss = { activeHitTarget = null },
                onSelect = { pid ->
                    onSetSlotPid(slotIdx, pid)
                    activeHitTarget = null
                }
            )
        }

        is SensorHitTarget.GraphValue -> {
            val traceIdx = target.slotIndex
            val current = cfg.graphPids.getOrElse(traceIdx) { ObdPid.OIL_TEMP }
            SensorPickerDialog(
                title = "Sensore Linea ${traceIdx + 1}",
                selectedPid = current,
                config = cfg,
                showScaleFields = true,
                onDismiss = { activeHitTarget = null },
                onSelect = { pid ->
                    onSetGraphPid(traceIdx, pid)
                    activeHitTarget = null
                },
                onSaveGraphSettings = { pid, minM, maxM, style ->
                    onSaveSensorScale(pid, minM, maxM, style, false)
                    activeHitTarget = null
                }
            )
        }
    }
}
