package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DashboardConfig
import com.example.data.GraphLineStyle
import com.example.data.ObdPid
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Dialog opened by tapping a sensor directly on the AA preview.
 * Shows search bar + scrollable sensor list.
 * Min/Max scale inputs and native DashPathEffect line style selector are shown ONLY
 * when invoked from the GRAPH layout (showScaleFields = true).
 */
@Composable
internal fun SensorPickerDialog(
    title: String,
    selectedPid: ObdPid,
    config: DashboardConfig,
    allowedPids: List<ObdPid> = ObdPid.entries,
    showScaleFields: Boolean = false,
    onDismiss: () -> Unit,
    onSelect: (ObdPid) -> Unit,
    onSaveGraphSettings: (ObdPid, Float, Float, GraphLineStyle) -> Unit = { _, _, _, _ -> }
) {
    val units = config.unitSystem
    val theme = config.themeFor(selectedPid)
    val unitLabel = selectedPid.unitFor(units)

    var minText by remember(selectedPid, units) {
        mutableStateOf(selectedPid.formatValue(theme.minMetric, units))
    }
    var maxText by remember(selectedPid, units) {
        mutableStateOf(selectedPid.formatValue(theme.maxMetric, units))
    }
    var lineStyle by remember(selectedPid) {
        mutableStateOf(theme.lineStyle)
    }
    var scaleError by remember { mutableStateOf<String?>(null) }

    var query by remember { mutableStateOf("") }
    val filtered = remember(query, allowedPids) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allowedPids
        else allowedPids.filter { pid ->
            pid.label.lowercase().contains(q) ||
                pid.shortLabel.lowercase().contains(q) ||
                pid.command.lowercase().contains(q) ||
                pid.group.label.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showScaleFields) {
                    Text(
                        text = "SCALA ${selectedPid.shortLabel} ($unitLabel)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = minText,
                            onValueChange = {
                                minText = it
                                scaleError = null
                            },
                            label = { Text("Min") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sensor_scale_min_input")
                        )
                        OutlinedTextField(
                            value = maxText,
                            onValueChange = {
                                maxText = it
                                scaleError = null
                            },
                            label = { Text("Max") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sensor_scale_max_input")
                        )
                    }
                    scaleError?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = CrimsonDanger)
                    }

                    Text(
                        text = "STILE LINEA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val previewColor = Color(theme.graphColorArgb)
                        GraphLineStyle.entries.forEach { style ->
                            val selected = lineStyle == style
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { lineStyle = style }
                                    .testTag("graph_line_style_${style.id}"),
                                shape = RoundedCornerShape(12.dp),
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
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val effect = remember(style) {
                                        style.dashIntervals?.let { PathEffect.dashPathEffect(it, 0f) }
                                    }
                                    Canvas(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(10.dp)
                                    ) {
                                        drawLine(
                                            color = previewColor,
                                            start = Offset(0f, size.height / 2f),
                                            end = Offset(size.width, size.height / 2f),
                                            strokeWidth = if (style == GraphLineStyle.THICK) 11f else 5.5f,
                                            cap = StrokeCap.Round,
                                            pathEffect = effect
                                        )
                                    }
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "CAMBIA SENSORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cerca sensore...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sensor_picker_search")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = if (showScaleFields) 230.dp else 360.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(14.dp)),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Nessun sensore trovato",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { pid ->
                            val isSelected = pid == selectedPid
                            val dotColor = Color(config.themeFor(pid).normalColorArgb)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { onSelect(pid) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("sensor_option_${pid.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pid.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pid.shortLabel} · ${pid.group.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selezionato",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = if (showScaleFields) {
            { TextButton(onClick = onDismiss) { Text("Chiudi") } }
        } else {
            null
        },
        confirmButton = {
            if (showScaleFields) {
                TextButton(
                    onClick = {
                        val parsedMin = minText.trim().replace(',', '.').toFloatOrNull()
                        val parsedMax = maxText.trim().replace(',', '.').toFloatOrNull()
                        if (parsedMin == null || parsedMax == null) {
                            scaleError = "Inserisci valori numerici validi."
                            return@TextButton
                        }
                        if (parsedMax <= parsedMin) {
                            scaleError = "Max deve essere maggiore di Min."
                            return@TextButton
                        }
                        val metricMin = selectedPid.convertToMetric(parsedMin, units)
                        val metricMax = selectedPid.convertToMetric(parsedMax, units)
                        onSaveGraphSettings(selectedPid, metricMin, metricMax, lineStyle)
                    },
                    modifier = Modifier.testTag("sensor_scale_save_button")
                ) {
                    Text("Salva")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Chiudi") }
            }
        }
    )
}
