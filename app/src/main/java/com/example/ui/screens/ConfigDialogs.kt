package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.GaugeSlotConfig
import com.example.data.ObdPid
import com.example.data.TelemetryPalette
import com.example.data.UnitSystem
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
internal fun ColorSwatchPickerRow(
    selectedArgb: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelemetryPalette.swatches.forEach { (name, argb) ->
            val selected = argb == selectedArgb
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) Color.White else Color(0x66FFFFFF),
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = name,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SlotEditorDialog(
    initialSlot: GaugeSlotConfig,
    units: UnitSystem,
    onDismiss: () -> Unit,
    onSave: (GaugeSlotConfig) -> Unit
) {
    var selectedPid by remember { mutableStateOf(initialSlot.pid) }
    var minValue by remember { mutableFloatStateOf(initialSlot.minMetric) }
    var maxValue by remember { mutableFloatStateOf(initialSlot.maxMetric) }
    var warnValue by remember { mutableFloatStateOf(initialSlot.warningMetric) }
    var dangerValue by remember { mutableFloatStateOf(initialSlot.dangerMetric) }
    var normalColor by remember { mutableIntStateOf(initialSlot.normalColorArgb) }
    var warnColor by remember { mutableIntStateOf(initialSlot.warningColorArgb) }
    var dangerColor by remember { mutableIntStateOf(initialSlot.dangerColorArgb) }

    val sliderMin = minOf(selectedPid.defaultMin, minValue)
    val sliderMax = maxOf(selectedPid.defaultMax, maxValue).coerceAtLeast(sliderMin + 1f)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configura Slot ${initialSlot.slotIndex + 1}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Sensore OBD2", style = MaterialTheme.typography.labelLarge)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(12.dp)),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(ObdPid.entries.size) { i ->
                        val pid = ObdPid.entries[i]
                        val isSelected = pid == selectedPid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable {
                                    selectedPid = pid
                                    minValue = pid.defaultMin
                                    maxValue = pid.defaultMax
                                    warnValue = pid.defaultWarning
                                    dangerValue = pid.defaultDanger
                                    normalColor = GaugeSlotConfig.defaultNormalColor(pid)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pid.label, style = MaterialTheme.typography.bodyMedium)
                            Text(pid.shortLabel, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // Scale min/max
                Text("Scala barra (Min / Max)", style = MaterialTheme.typography.labelLarge)
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Minimo", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${selectedPid.formatValue(minValue, units)} ${selectedPid.unitFor(units)}",
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    Slider(
                        value = minValue.coerceIn(sliderMin, sliderMax),
                        onValueChange = {
                            minValue = it
                            if (maxValue <= it + 0.2f) maxValue = (it + 1f).coerceAtMost(sliderMax)
                            warnValue = warnValue.coerceIn(minValue, maxValue)
                            dangerValue = dangerValue.coerceIn(minValue, maxValue)
                        },
                        valueRange = sliderMin..sliderMax
                    )
                }
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Massimo", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${selectedPid.formatValue(maxValue, units)} ${selectedPid.unitFor(units)}",
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    Slider(
                        value = maxValue.coerceIn(sliderMin, sliderMax),
                        onValueChange = {
                            maxValue = maxOf(it, minValue + 0.2f)
                            warnValue = warnValue.coerceIn(minValue, maxValue)
                            dangerValue = dangerValue.coerceIn(minValue, maxValue)
                        },
                        valueRange = sliderMin..sliderMax
                    )
                }

                // Thresholds
                Text("Limiti avviso e pericolo", style = MaterialTheme.typography.labelLarge)
                Column {
                    Text(
                        "Soglia avviso: ${selectedPid.formatValue(warnValue, units)} ${selectedPid.unitFor(units)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(warnColor)
                    )
                    Slider(
                        value = warnValue.coerceIn(minValue, maxValue.coerceAtLeast(minValue + 0.1f)),
                        onValueChange = {
                            warnValue = it
                            if (dangerValue < it) dangerValue = it
                        },
                        valueRange = minValue..maxValue.coerceAtLeast(minValue + 0.1f),
                        colors = SliderDefaults.colors(thumbColor = Color(warnColor), activeTrackColor = Color(warnColor))
                    )
                }
                Column {
                    Text(
                        "Soglia pericolo: ${selectedPid.formatValue(dangerValue, units)} ${selectedPid.unitFor(units)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(dangerColor)
                    )
                    Slider(
                        value = dangerValue.coerceIn(minValue, maxValue.coerceAtLeast(minValue + 0.1f)),
                        onValueChange = {
                            dangerValue = it
                            if (warnValue > it) warnValue = it
                        },
                        valueRange = minValue..maxValue.coerceAtLeast(minValue + 0.1f),
                        colors = SliderDefaults.colors(thumbColor = Color(dangerColor), activeTrackColor = Color(dangerColor))
                    )
                }

                // Custom bar/accent colors
                Text("Colore normale", style = MaterialTheme.typography.labelMedium, color = Color(normalColor))
                ColorSwatchPickerRow(selectedArgb = normalColor, onSelect = { normalColor = it })

                Text("Colore avviso", style = MaterialTheme.typography.labelMedium, color = Color(warnColor))
                ColorSwatchPickerRow(selectedArgb = warnColor, onSelect = { warnColor = it })

                Text("Colore pericolo", style = MaterialTheme.typography.labelMedium, color = Color(dangerColor))
                ColorSwatchPickerRow(selectedArgb = dangerColor, onSelect = { dangerColor = it })
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val safeMax = maxValue.coerceAtLeast(minValue + 0.1f)
                    onSave(
                        GaugeSlotConfig(
                            slotIndex = initialSlot.slotIndex,
                            pid = selectedPid,
                            minMetric = minValue,
                            maxMetric = safeMax,
                            warningMetric = warnValue.coerceIn(minValue, safeMax),
                            dangerMetric = dangerValue.coerceIn(minValue, safeMax),
                            normalColorArgb = normalColor,
                            warningColorArgb = warnColor,
                            dangerColorArgb = dangerColor
                        )
                    )
                }
            ) {
                Text("Salva")
            }
        }
    )
}

@Composable
internal fun GraphTraceEditorDialog(
    traceIndex: Int,
    initialPid: ObdPid,
    initialColorArgb: Int,
    onDismiss: () -> Unit,
    onSave: (ObdPid, Int) -> Unit
) {
    var selectedPid by remember { mutableStateOf(initialPid) }
    var selectedColor by remember { mutableIntStateOf(initialColorArgb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Traccia ${traceIndex + 1} grafico") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Colore linea", style = MaterialTheme.typography.labelLarge, color = Color(selectedColor))
                ColorSwatchPickerRow(selectedArgb = selectedColor, onSelect = { selectedColor = it })

                Text("Sensore OBD2", style = MaterialTheme.typography.labelLarge)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(12.dp)),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(ObdPid.entries.size) { i ->
                        val pid = ObdPid.entries[i]
                        val isSelected = pid == selectedPid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable { selectedPid = pid }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(pid.label, style = MaterialTheme.typography.bodyMedium)
                            Text(pid.shortLabel, fontFamily = JetBrainsMonoFontFamily, color = Color(selectedColor))
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selectedPid, selectedColor) }) { Text("Salva") }
        }
    )
}
