package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DashboardConfig
import com.example.data.DashboardPage
import com.example.data.ValuesGridLayout
import com.example.data.WheelMetric
import com.example.ui.theme.AmberWarn

/**
 * Dialog opened from the edit pencil button in the top-right corner of the 800x480 AA preview.
 * Shows ONLY options relevant to the currently active layout.
 */
@Composable
internal fun LayoutOptionsDialog(
    config: DashboardConfig,
    onSetShowHoodSensor: (Boolean) -> Unit,
    onSetShowIntakeTemp: (Boolean) -> Unit,
    onSetShowBatteryVoltage: (Boolean) -> Unit,
    onToggleWheelMetric: (WheelMetric) -> Unit,
    onSelectValuesGridLayout: (ValuesGridLayout) -> Unit,
    onSetGraphCount: (Int) -> Unit,
    onSetGraphDynamicScale: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Opzioni · ${config.activePage.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (config.activePage) {
                    DashboardPage.TOP_VIEW -> {
                        ToggleOptionRow(
                            title = "Sensore sul cofano",
                            subtitle = if (config.showHoodSensor) config.topViewHoodPid.label else "Nascosto",
                            checked = config.showHoodSensor,
                            onCheckedChange = onSetShowHoodSensor,
                            testTag = "toggle_show_hood"
                        )

                        ToggleOptionRow(
                            title = "Sensore destra (alto)",
                            subtitle = if (config.showIntakeTemp) config.topViewLeftMidPid.label else "Nascosto",
                            checked = config.showIntakeTemp,
                            onCheckedChange = onSetShowIntakeTemp,
                            testTag = "toggle_show_iat"
                        )

                        ToggleOptionRow(
                            title = "Sensore destra (basso)",
                            subtitle = if (config.showBatteryVoltage) config.topViewLeftBottomPid.label else "Nascosto",
                            checked = config.showBatteryVoltage,
                            onCheckedChange = onSetShowBatteryVoltage,
                            testTag = "toggle_show_battery"
                        )

                        Text(
                            text = "Tocca uno dei 3 campi nell'anteprima per scegliere qualsiasi sensore.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Valori sulle 4 ruote (sempre visibili, min 1)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WheelMetric.entries.forEach { metric ->
                                    FilterChip(
                                        selected = metric in config.wheelMetrics,
                                        onClick = { onToggleWheelMetric(metric) },
                                        label = { Text(metric.label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("wheel_metric_${metric.id}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }
                            if (WheelMetric.SPEED in config.wheelMetrics) {
                                Text(
                                    text = "La velocità ruota usa i PID ABS/DSC (header 760, 222B06..09).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberWarn
                                )
                            }
                        }
                    }

                    DashboardPage.VALUES -> {
                        Text(
                            text = "Numero e disposizione sensori (1–6)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        ValuesGridLayout.entries.chunked(3).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { grid ->
                                    FilterChip(
                                        selected = config.valuesGridLayout == grid,
                                        onClick = { onSelectValuesGridLayout(grid) },
                                        label = { Text(grid.label) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("values_grid_${grid.id}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Tocca una scheda nella schermata AA per scegliere quale sensore mostrare. Colori e soglie si regolano nella scheda Temi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    DashboardPage.GRAPH -> {
                        Text(
                            text = "Numero linee sul grafico (1–4)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (1..4).forEach { count ->
                                FilterChip(
                                    selected = config.graphCount == count,
                                    onClick = { onSetGraphCount(count) },
                                    label = { Text("$count") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("graph_count_$count"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                        Text(
                            text = "Scala verticale grafico",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !config.graphDynamicScale,
                                onClick = { onSetGraphDynamicScale(false) },
                                label = { Text("Fissa", maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("graph_scale_fixed"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                            FilterChip(
                                selected = config.graphDynamicScale,
                                onClick = { onSetGraphDynamicScale(true) },
                                label = { Text("Dinamica", maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("graph_scale_dynamic"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                        Text(
                            text = if (config.graphDynamicScale) {
                                "Zoom automatico sui valori visibili (±20% margine, scala condivisa per stessa unità). Tocca un valore a sinistra per cambiare sensore."
                            } else {
                                "Usa i limiti Min/Max fissi di ogni sensore. Tocca un valore a sinistra per cambiare sensore e regolare la scala."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fatto") }
        }
    )
}

@Composable
private fun ToggleOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
