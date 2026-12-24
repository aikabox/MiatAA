package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GaugeSlotConfig
import com.example.data.HoodSensor
import com.example.data.ObdPid
import com.example.data.UnitSystem
import com.example.data.ValuesGridLayout
import com.example.data.WheelMetric
import com.example.ui.MainUiState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun ConfigScreen(
    state: MainUiState,
    onSelectUnits: (UnitSystem) -> Unit,
    onSelectHoodSensor: (HoodSensor) -> Unit,
    onToggleWheelMetric: (WheelMetric) -> Unit,
    onSelectValuesGridLayout: (ValuesGridLayout) -> Unit,
    onUpdateSlot: (GaugeSlotConfig) -> Unit,
    onSetGraphCount: (Int) -> Unit,
    onSetGraphPid: (Int, ObdPid) -> Unit,
    onSetGraphColor: (Int, Int) -> Unit,
    onSetTpmsThresholds: (Float, Float) -> Unit,
    onSetOilThresholds: (Float, Float) -> Unit,
    onSetOilTempUseGenericPid: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    var editingSlot by remember { mutableStateOf<GaugeSlotConfig?>(null) }
    var editingGraphIndex by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                Text(
                    text = "Personalizza Cruscotto",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Configura vista dall'alto, layout valori (1–6) e grafico (1–4)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. VISTA DALL'ALTO customization
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1 · VISTA DALL'ALTO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text("Sensore sul cofano", style = MaterialTheme.typography.bodyLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HoodSensor.entries.forEach { sensor ->
                            FilterChip(
                                selected = cfg.hoodSensor == sensor,
                                onClick = { onSelectHoodSensor(sensor) },
                                label = { Text(sensor.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("hood_chip_${sensor.id}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }

                    Text("Valori per ogni ruota (almeno 1)", style = MaterialTheme.typography.bodyLarge)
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
                    if (WheelMetric.SPEED in cfg.wheelMetrics) {
                        Text(
                            text = "Nota: la velocità ruota usa i PID ABS/DSC su header 760 (222B06..09); verifica su auto la risposta della centralina.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarn
                        )
                    }

                    // Oil temp color thresholds
                    Text(
                        text = "SOGLIE COLORE OLIO MOTORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThresholdLegendChip(
                            color = AmberWarn,
                            text = "< ${formatTemp(cfg.oilColdMaxC, cfg.unitSystem)}",
                            modifier = Modifier.weight(1f)
                        )
                        ThresholdLegendChip(
                            color = EmeraldLive,
                            text = "OK",
                            modifier = Modifier.weight(0.65f)
                        )
                        ThresholdLegendChip(
                            color = CrimsonDanger,
                            text = "> ${formatTemp(cfg.oilHotMinC, cfg.unitSystem)}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Olio freddo fino a (giallo → verde)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = formatTemp(cfg.oilColdMaxC, cfg.unitSystem),
                                fontFamily = JetBrainsMonoFontFamily,
                                color = AmberWarn
                            )
                        }
                        Slider(
                            value = cfg.oilColdMaxC,
                            onValueChange = { onSetOilThresholds(it, maxOf(it + 5f, cfg.oilHotMinC)) },
                            valueRange = 45f..100f,
                            colors = SliderDefaults.colors(thumbColor = AmberWarn, activeTrackColor = AmberWarn),
                            modifier = Modifier.testTag("oil_cold_slider")
                        )
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Olio eccessivo oltre (verde → rosso)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = formatTemp(cfg.oilHotMinC, cfg.unitSystem),
                                fontFamily = JetBrainsMonoFontFamily,
                                color = CrimsonDanger
                            )
                        }
                        Slider(
                            value = cfg.oilHotMinC,
                            onValueChange = { onSetOilThresholds(minOf(cfg.oilColdMaxC, it - 5f), it) },
                            valueRange = 95f..135f,
                            colors = SliderDefaults.colors(thumbColor = CrimsonDanger, activeTrackColor = CrimsonDanger),
                            modifier = Modifier.testTag("oil_hot_slider")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fallback olio generico (015C)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Spento usa 221310 su header 7E0",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = cfg.oilTempUseGenericPid,
                            onCheckedChange = onSetOilTempUseGenericPid,
                            modifier = Modifier.testTag("oil_generic_pid_switch")
                        )
                    }

                    // TPMS pressure thresholds
                    Text(
                        text = "SOGLIE COLORE PRESSIONE GOMME",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThresholdLegendChip(
                            color = CrimsonDanger,
                            text = "< ${formatPressure(cfg.tpmsMinBar, cfg.unitSystem)}",
                            modifier = Modifier.weight(1f)
                        )
                        ThresholdLegendChip(
                            color = EmeraldLive,
                            text = "OK",
                            modifier = Modifier.weight(0.65f)
                        )
                        ThresholdLegendChip(
                            color = AmberWarn,
                            text = "> ${formatPressure(cfg.tpmsMaxBar, cfg.unitSystem)}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Minima (rosso sotto)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = formatPressure(cfg.tpmsMinBar, cfg.unitSystem),
                                fontFamily = JetBrainsMonoFontFamily,
                                color = CrimsonDanger
                            )
                        }
                        Slider(
                            value = cfg.tpmsMinBar,
                            onValueChange = { onSetTpmsThresholds(it, maxOf(it, cfg.tpmsMaxBar)) },
                            valueRange = 1.60f..2.40f,
                            colors = SliderDefaults.colors(thumbColor = CrimsonDanger, activeTrackColor = CrimsonDanger),
                            modifier = Modifier.testTag("tpms_min_slider")
                        )
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Massima (giallo sopra)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = formatPressure(cfg.tpmsMaxBar, cfg.unitSystem),
                                fontFamily = JetBrainsMonoFontFamily,
                                color = AmberWarn
                            )
                        }
                        Slider(
                            value = cfg.tpmsMaxBar,
                            onValueChange = { onSetTpmsThresholds(minOf(cfg.tpmsMinBar, it), it) },
                            valueRange = 1.80f..2.60f,
                            colors = SliderDefaults.colors(thumbColor = AmberWarn, activeTrackColor = AmberWarn),
                            modifier = Modifier.testTag("tpms_max_slider")
                        )
                    }
                }
            }
        }

        // 2. LAYOUT VALORI customization (1..6 sensors, presets, limits, colors)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "2 · LAYOUT VALORI (1–6 SENSORI)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ValuesGridLayout.entries.forEach { grid ->
                            FilterChip(
                                selected = cfg.valuesGridLayout == grid,
                                onClick = { onSelectValuesGridLayout(grid) },
                                label = { Text(grid.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("values_grid_${grid.id}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }

                    (0 until cfg.valuesGridLayout.count).forEach { idx ->
                        val slot = cfg.slotFor(idx)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable { editingSlot = slot }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("edit_slot_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Slot ${idx + 1} · ${slot.pid.label}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(slot.normalColorArgb)))
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(slot.warningColorArgb)))
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(slot.dangerColorArgb)))
                                    Text(
                                        text = "${slot.pid.formatValue(slot.minMetric, cfg.unitSystem)}–${slot.pid.formatValue(slot.maxMetric, cfg.unitSystem)} ${slot.pid.unitFor(cfg.unitSystem)}  ·  Avviso ${slot.pid.formatValue(slot.warningMetric, cfg.unitSystem)} / ${slot.pid.formatValue(slot.dangerMetric, cfg.unitSystem)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Modifica slot ${idx + 1}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // 3. LAYOUT GRAFICO customization (up to 4 traces)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "3 · LAYOUT GRAFICO (FINO A 4 LINEE)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (1..4).forEach { count ->
                            FilterChip(
                                selected = cfg.graphCount == count,
                                onClick = { onSetGraphCount(count) },
                                label = { Text("$count ${if (count == 1) "linea" else "linee"}") },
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

                    cfg.activeGraphPids().forEachIndexed { idx, pid ->
                        val traceColor = Color(cfg.graphColorFor(idx))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, traceColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .clickable { editingGraphIndex = idx }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("edit_graph_trace_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(Modifier.size(14.dp).clip(CircleShape).background(traceColor))
                                Text("Linea ${idx + 1}: ${pid.label}", style = MaterialTheme.typography.bodyLarge)
                            }
                            Text(pid.shortLabel, fontFamily = JetBrainsMonoFontFamily, color = traceColor)
                        }
                    }
                }
            }
        }

        // 4. Unit System
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "UNITÀ DI MISURA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UnitSystem.entries.forEach { u ->
                            FilterChip(
                                selected = cfg.unitSystem == u,
                                onClick = { onSelectUnits(u) },
                                label = { Text(if (u == UnitSystem.METRIC) "Metrico (bar, °C)" else "Imperiale (psi, °F)") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("unit_chip_${u.id}"),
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

        item { Spacer(Modifier.height(12.dp)) }
    }

    editingSlot?.let { slot ->
        SlotEditorDialog(
            initialSlot = slot,
            units = cfg.unitSystem,
            onDismiss = { editingSlot = null },
            onSave = { updated ->
                onUpdateSlot(updated)
                editingSlot = null
            }
        )
    }

    editingGraphIndex?.let { traceIdx ->
        val currentPid = cfg.graphPids.getOrElse(traceIdx) { ObdPid.OIL_TEMP }
        val currentColor = cfg.graphColorFor(traceIdx)
        GraphTraceEditorDialog(
            traceIndex = traceIdx,
            initialPid = currentPid,
            initialColorArgb = currentColor,
            onDismiss = { editingGraphIndex = null },
            onSave = { pid, colorArgb ->
                onSetGraphPid(traceIdx, pid)
                onSetGraphColor(traceIdx, colorArgb)
                editingGraphIndex = null
            }
        )
    }
}

@Composable
private fun ThresholdLegendChip(
    color: Color,
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatTemp(tempC: Float, units: UnitSystem): String {
    return if (units == UnitSystem.IMPERIAL) {
        String.format(Locale.US, "%.0f°F", tempC * 9f / 5f + 32f)
    } else {
        String.format(Locale.US, "%.0f°C", tempC)
    }
}

private fun formatPressure(bar: Float, units: UnitSystem): String {
    return if (units == UnitSystem.IMPERIAL) {
        String.format(Locale.US, "%.1f psi", bar * 14.5038f)
    } else {
        String.format(Locale.US, "%.2f bar", bar)
    }
}
