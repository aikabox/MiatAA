package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BandMode
import com.example.data.SensorTheme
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
                    .size(34.dp)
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
internal fun SensorThemeEditorDialog(
    initialTheme: SensorTheme,
    units: UnitSystem,
    initialApplyToAllWheels: Boolean,
    onDismiss: () -> Unit,
    onSave: (SensorTheme, Boolean) -> Unit,
    onReset: (Boolean) -> Unit
) {
    val pid = initialTheme.pid
    val hasWheelPeers = pid.wheelPeers().size > 1

    val minValue = initialTheme.minMetric
    val maxValue = initialTheme.maxMetric.coerceAtLeast(minValue + 0.2f)

    var dynamicColor by remember { mutableStateOf(initialTheme.dynamicColor) }
    var bandMode by remember { mutableStateOf(initialTheme.bandMode) }
    var lowThreshold by remember { mutableFloatStateOf(initialTheme.thresholdLowMetric.coerceIn(minValue, maxValue)) }
    var highThreshold by remember { mutableFloatStateOf(initialTheme.thresholdHighMetric.coerceIn(minValue, maxValue)) }
    var lowColor by remember { mutableIntStateOf(initialTheme.lowColorArgb) }
    var normalColor by remember { mutableIntStateOf(initialTheme.normalColorArgb) }
    var highColor by remember { mutableIntStateOf(initialTheme.highColorArgb) }
    var graphColor by remember { mutableIntStateOf(initialTheme.graphColorArgb) }
    var applyToAllWheels by remember(pid, initialApplyToAllWheels) { mutableStateOf(hasWheelPeers && initialApplyToAllWheels) }

    val unit = pid.unitFor(units)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pid.label) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live color / band preview bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                ) {
                    if (!dynamicColor) {
                        Box(Modifier.fillMaxWidth().height(10.dp).background(Color(normalColor)))
                    } else {
                        if (bandMode == BandMode.THREE_BAND) {
                            Box(Modifier.weight(1f).height(10.dp).background(Color(lowColor)))
                        }
                        Box(Modifier.weight(1.2f).height(10.dp).background(Color(normalColor)))
                        Box(Modifier.weight(1f).height(10.dp).background(Color(highColor)))
                    }
                }

                // Dynamic color toggle (default ON)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Colore dinamico", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (dynamicColor) "Gestione fasce e soglie attiva"
                            else "Colore unico fisso su tutti i layout",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = dynamicColor,
                        onCheckedChange = { dynamicColor = it },
                        modifier = Modifier.testTag("dynamic_color_switch")
                    )
                }

                if (dynamicColor) {
                    // 2 or 3 bands selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BandMode.entries.forEach { mode ->
                            FilterChip(
                                selected = bandMode == mode,
                                onClick = { bandMode = mode },
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("band_mode_${mode.id}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }

                    // Thresholds (Min/Max scale is edited directly by tapping the sensor in the AA preview)
                    if (bandMode == BandMode.THREE_BAND) {
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Soglia bassa (1ª → 2ª)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${pid.formatValue(lowThreshold, units)} $unit",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = Color(lowColor)
                                )
                            }
                            Slider(
                                value = lowThreshold.coerceIn(minValue, maxValue),
                                onValueChange = {
                                    lowThreshold = it
                                    if (highThreshold < it) highThreshold = it
                                },
                                valueRange = minValue..maxValue,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(lowColor),
                                    activeTrackColor = Color(lowColor)
                                )
                            )
                        }
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                if (bandMode == BandMode.THREE_BAND) "Soglia alta (2ª → 3ª)" else "Soglia cambio colore",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "${pid.formatValue(highThreshold, units)} $unit",
                                fontFamily = JetBrainsMonoFontFamily,
                                color = Color(highColor)
                            )
                        }
                        Slider(
                            value = highThreshold.coerceIn(minValue, maxValue),
                            onValueChange = {
                                highThreshold = it
                                if (bandMode == BandMode.THREE_BAND && lowThreshold > it) lowThreshold = it
                            },
                            valueRange = minValue..maxValue,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(highColor),
                                activeTrackColor = Color(highColor)
                            )
                        )
                    }

                    // Band colors
                    if (bandMode == BandMode.THREE_BAND) {
                        Text("Colore fascia bassa", style = MaterialTheme.typography.labelMedium, color = Color(lowColor))
                        ColorSwatchPickerRow(selectedArgb = lowColor, onSelect = { lowColor = it })
                    }
                    Text(
                        if (bandMode == BandMode.THREE_BAND) "Colore fascia normale (OK)" else "Colore normale",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(normalColor)
                    )
                    ColorSwatchPickerRow(selectedArgb = normalColor, onSelect = { normalColor = it })

                    Text("Colore fascia alta", style = MaterialTheme.typography.labelMedium, color = Color(highColor))
                    ColorSwatchPickerRow(selectedArgb = highColor, onSelect = { highColor = it })

                    Text("Colore linea sul grafico", style = MaterialTheme.typography.labelMedium, color = Color(graphColor))
                    ColorSwatchPickerRow(selectedArgb = graphColor, onSelect = { graphColor = it })
                } else {
                    // Single fixed color mode
                    Text("Colore unico sensore", style = MaterialTheme.typography.labelMedium, color = Color(normalColor))
                    ColorSwatchPickerRow(
                        selectedArgb = normalColor,
                        onSelect = { chosen ->
                            normalColor = chosen
                            graphColor = chosen
                        }
                    )
                }

                if (hasWheelPeers) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Applica a tutte le 4 ruote", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Mantiene uguali colori e soglie su ANT/POST SX e DX",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = applyToAllWheels,
                            onCheckedChange = { applyToAllWheels = it }
                        )
                    }
                }

                TextButton(
                    onClick = { onReset(applyToAllWheels) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Ripristina predefiniti")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val finalHigh = highThreshold.coerceIn(minValue, maxValue)
                    val finalLow = lowThreshold.coerceIn(minValue, finalHigh)
                    onSave(
                        SensorTheme(
                            pid = pid,
                            bandMode = bandMode,
                            minMetric = minValue,
                            maxMetric = maxValue,
                            thresholdLowMetric = finalLow,
                            thresholdHighMetric = finalHigh,
                            lowColorArgb = lowColor,
                            normalColorArgb = normalColor,
                            highColorArgb = highColor,
                            graphColorArgb = if (dynamicColor) graphColor else normalColor,
                            dynamicColor = dynamicColor,
                            lineStyle = initialTheme.lineStyle
                        ),
                        applyToAllWheels
                    )
                }
            ) {
                Text("Salva")
            }
        }
    )
}
