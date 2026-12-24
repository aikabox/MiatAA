package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.theme.AppIcons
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionState
import com.example.data.DashboardPage
import com.example.ui.MainUiState
import com.example.ui.components.CarDisplayPreviewCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryReadoutTile
import com.example.ui.theme.AmberWarn

@Composable
fun CockpitScreen(
    state: MainUiState,
    onSelectPage: (DashboardPage) -> Unit,
    onToggleSimulation: () -> Unit,
    onResetPeaks: () -> Unit,
    onOpenAdapterTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    val snap = state.telemetry

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                        text = "MiatAA",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val activeCount = cfg.activeDisplayedPids().size
                    Text(
                        text = "MX-5 ND2 · $activeCount PID attivi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    connectionState = state.connectionState,
                    isSimulationMode = snap.isSimulationMode
                )
            }
        }

        if (snap.isSimulationMode) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = AmberWarn.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "Simulazione banco attiva: dati sintetici MX-5 ND per verificare la leggibilità 800×480.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberWarn,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Pixel-accurate 800x480 MZD Connect live preview
        item {
            CarDisplayPreviewCard(
                config = cfg,
                snapshot = snap,
                connectionState = state.connectionState,
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }

        // Action Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenAdapterTab,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("connect_nexlink_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(AppIcons.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.connectionState is ConnectionState.Connected) "Nexlink Live" else "Connetti BLE",
                        maxLines = 1
                    )
                }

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

        // Layout switcher (only section kept per user request; Style & Color removed)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "LAYOUT",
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

        // Quick numeric readout tiles for the active configured slots
        item {
            val activeSlots = cfg.activeSlots()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SENSORI ATTIVI (${cfg.valuesGridLayout.label.uppercase()})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                activeSlots.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { slot ->
                            TelemetryReadoutTile(slot, cfg, snap, Modifier.weight(1f))
                        }
                        if (pair.size == 1 && activeSlots.size > 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
