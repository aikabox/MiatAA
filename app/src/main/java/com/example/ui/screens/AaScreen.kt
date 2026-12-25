package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionState
import com.example.data.DashboardPage
import com.example.data.HoodSensor
import com.example.data.ObdPid
import com.example.data.ValuesGridLayout
import com.example.data.WheelMetric
import com.example.ui.MainUiState
import com.example.ui.components.CarDisplayPreviewCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryReadoutTile
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AppIcons
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AaScreen(
    state: MainUiState,
    onSelectPage: (DashboardPage) -> Unit,
    onSetShowHoodSensor: (Boolean) -> Unit,
    onSelectHoodSensor: (HoodSensor) -> Unit,
    onSetShowIntakeTemp: (Boolean) -> Unit,
    onSetShowBatteryVoltage: (Boolean) -> Unit,
    onToggleWheelMetric: (WheelMetric) -> Unit,
    onSelectValuesGridLayout: (ValuesGridLayout) -> Unit,
    onSetSlotPid: (Int, ObdPid) -> Unit,
    onSetGraphCount: (Int) -> Unit,
    onSetGraphPid: (Int, ObdPid) -> Unit,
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
    var pickingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pickingGraphIndex by remember { mutableStateOf<Int?>(null) }
    var pickingHood by remember { mutableStateOf(false) }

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
                else -> if (cfg.savedDeviceAddress != null) "Nexlink pronto: ${cfg.savedDeviceName ?: cfg.savedDeviceAddress}" else "Nessun dongle BLE abbinato"
            }
            val subtitleText = when {
                snap.isSimulationMode -> "Simulazione banco attiva (dati fittizi per test 800×480)"
                isConnected -> "Latenza media ${state.gattDebug.avgLatencyMs} ms · ${String.format(java.util.Locale.US, "%.1f", snap.hz)} camp/s"
                cfg.savedDeviceAddress != null -> "Tocca per connettere o aprire la scheda BLE"
                else -> "Configura il Nexas Nexlink in Impostazioni"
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

        // 800x480 live preview with edit pencil icon in top-right corner
        item {
            CarDisplayPreviewCard(
                config = cfg,
                snapshot = snap,
                connectionState = state.connectionState,
                onEditLayout = { showLayoutOptions = true },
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
                        text = if (snap.isSimulationMode) "Ferma demo" else "Simula banco",
                        maxLines = 1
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

        // Layout switcher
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardPage.entries.forEach { page ->
                        FilterChip(
                            selected = cfg.activePage == page,
                            onClick = { onSelectPage(page) },
                            label = { Text(page.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("page_chip_${page.id}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }

        // Context-aware direct sensor controls under the preview
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (cfg.activePage) {
                    DashboardPage.TOP_VIEW -> {
                        Text(
                            text = "CAMPI ATTIVI · VISTA DALL'ALTO (MATITA PER ATTIVARE/DISATTIVARE)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val extraCards = buildList {
                            if (cfg.showHoodSensor) {
                                add(Triple(cfg.hoodSensor.pid, "Cofano · tocca per cambiare") { pickingHood = true })
                            }
                            if (cfg.showIntakeTemp) {
                                add(Triple(ObdPid.INTAKE_TEMP, "Aria aspirata (sx)", null))
                            }
                            if (cfg.showBatteryVoltage) {
                                add(Triple(ObdPid.VOLTAGE, "Batteria (basso sx)", null))
                            }
                        }
                        extraCards.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { (pid, sub, action) ->
                                    TelemetryReadoutTile(
                                        pid = pid,
                                        config = cfg,
                                        snapshot = snap,
                                        subtitleOverride = sub,
                                        onClick = action,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1 && extraCards.size > 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        // Quick wheel metrics selector (strictly wheel metrics)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "METRICHE SULLE 4 RUOTE (SOLO RUOTE, MIN 1)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WheelMetric.entries.forEach { metric ->
                                        FilterChip(
                                            selected = metric in cfg.wheelMetrics,
                                            onClick = { onToggleWheelMetric(metric) },
                                            label = { Text(metric.label) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.primary
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DashboardPage.VALUES -> {
                        Text(
                            text = "SENSORI ATTIVI (${cfg.valuesGridLayout.label.uppercase()}) · TOCCA PER CAMBIARE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val activeSlots = cfg.activeSlots()
                        activeSlots.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { slot ->
                                    TelemetryReadoutTile(
                                        pid = slot.pid,
                                        config = cfg,
                                        snapshot = snap,
                                        subtitleOverride = "Slot ${slot.slotIndex + 1} · tocca per cambiare",
                                        onClick = { pickingSlotIndex = slot.slotIndex },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("aa_slot_tile_${slot.slotIndex}")
                                    )
                                }
                                if (pair.size == 1 && activeSlots.size > 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    DashboardPage.GRAPH -> {
                        Text(
                            text = "LINEE GRAFICO (${cfg.graphCount}) · TOCCA PER CAMBIARE SENSORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val activePids = cfg.activeGraphPids()
                        activePids.chunked(2).forEachIndexed { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEachIndexed { colIdx, pid ->
                                    val traceIdx = rowIdx * 2 + colIdx
                                    TelemetryReadoutTile(
                                        pid = pid,
                                        config = cfg,
                                        snapshot = snap,
                                        useGraphColor = true,
                                        subtitleOverride = "Linea ${traceIdx + 1} · tocca per cambiare",
                                        onClick = { pickingGraphIndex = traceIdx },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("aa_graph_tile_$traceIdx")
                                    )
                                }
                                if (pair.size == 1 && activePids.size > 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showLayoutOptions) {
        LayoutOptionsDialog(
            config = cfg,
            onSetShowHoodSensor = onSetShowHoodSensor,
            onSelectHoodSensor = onSelectHoodSensor,
            onSetShowIntakeTemp = onSetShowIntakeTemp,
            onSetShowBatteryVoltage = onSetShowBatteryVoltage,
            onToggleWheelMetric = onToggleWheelMetric,
            onSelectValuesGridLayout = onSelectValuesGridLayout,
            onSetGraphCount = onSetGraphCount,
            onDismiss = { showLayoutOptions = false }
        )
    }

    pickingSlotIndex?.let { slotIdx ->
        val current = cfg.slotFor(slotIdx).pid
        SensorPickerDialog(
            title = "Sensore Slot ${slotIdx + 1}",
            selectedPid = current,
            config = cfg,
            onDismiss = { pickingSlotIndex = null },
            onSelect = { pid ->
                onSetSlotPid(slotIdx, pid)
                pickingSlotIndex = null
            }
        )
    }

    pickingGraphIndex?.let { traceIdx ->
        val current = cfg.graphPids.getOrElse(traceIdx) { ObdPid.OIL_TEMP }
        SensorPickerDialog(
            title = "Sensore Linea ${traceIdx + 1}",
            selectedPid = current,
            config = cfg,
            onDismiss = { pickingGraphIndex = null },
            onSelect = { pid ->
                onSetGraphPid(traceIdx, pid)
                pickingGraphIndex = null
            }
        )
    }

    if (pickingHood) {
        SensorPickerDialog(
            title = "Sensore sul cofano",
            selectedPid = cfg.hoodSensor.pid,
            config = cfg,
            allowedPids = HoodSensor.entries.map { it.pid },
            onDismiss = { pickingHood = false },
            onSelect = { pid ->
                val target = HoodSensor.entries.firstOrNull { it.pid == pid } ?: HoodSensor.OIL
                onSelectHoodSensor(target)
                pickingHood = false
            }
        )
    }
}
