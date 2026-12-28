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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BandMode
import com.example.data.ObdPid
import com.example.data.PidGroup
import com.example.data.SensorTheme
import com.example.ui.MainUiState
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ThemesScreen(
    state: MainUiState,
    onSaveSensorTheme: (SensorTheme, Boolean) -> Unit,
    onResetSensorTheme: (ObdPid, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    var query by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<PidGroup?>(null) }
    var editingPid by remember { mutableStateOf<ObdPid?>(null) }

    val filteredPids = remember(query, selectedGroup) {
        val q = query.trim().lowercase()
        ObdPid.entries.filter { pid ->
            val groupOk = selectedGroup == null || pid.group == selectedGroup
            val queryOk = q.isEmpty() ||
                pid.label.lowercase().contains(q) ||
                pid.shortLabel.lowercase().contains(q) ||
                pid.group.label.lowercase().contains(q)
            groupOk && queryOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                Text(
                    text = "Temi e soglie sensori",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Un profilo unico globale: colori dinamici o fissi valgono su tutti i layout AA",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cerca sensore...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("themes_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedGroup == null,
                    onClick = { selectedGroup = null },
                    label = { Text("Tutti (${ObdPid.entries.size})") },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
                PidGroup.entries.forEach { group ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = group },
                        label = { Text(group.label) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        items(filteredPids, key = { it.id }) { pid ->
            val theme = cfg.themeFor(pid)
            val unit = pid.unitFor(cfg.unitSystem)
            val thresholdLabel = when {
                !theme.dynamicColor -> "Colore fisso"
                theme.bandMode == BandMode.THREE_BAND ->
                    "3 fasce · < ${pid.formatValue(theme.thresholdLowMetric, cfg.unitSystem)} | ${pid.formatValue(theme.thresholdHighMetric, cfg.unitSystem)} $unit"
                else ->
                    "2 fasce · ≥ ${pid.formatValue(theme.thresholdHighMetric, cfg.unitSystem)} $unit"
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .clickable { editingPid = pid }
                    .testTag("theme_sensor_${pid.id}"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(theme.graphColorArgb))
                            )
                            Text(
                                text = pid.label,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        ) {
                            if (!theme.dynamicColor) {
                                Box(Modifier.fillMaxWidth().height(6.dp).background(Color(theme.normalColorArgb)))
                            } else {
                                if (theme.bandMode == BandMode.THREE_BAND) {
                                    Box(Modifier.weight(1f).height(6.dp).background(Color(theme.lowColorArgb)))
                                }
                                Box(Modifier.weight(1.2f).height(6.dp).background(Color(theme.normalColorArgb)))
                                Box(Modifier.weight(1f).height(6.dp).background(Color(theme.highColorArgb)))
                            }
                        }
                        Text(
                            text = thresholdLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Modifica tema ${pid.label}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    editingPid?.let { pid ->
        SensorThemeEditorDialog(
            initialTheme = cfg.themeFor(pid),
            units = cfg.unitSystem,
            initialApplyToAllWheels = cfg.shouldApplyThemeToAllWheels(pid),
            onDismiss = { editingPid = null },
            onSave = { updated, applyToAllWheels ->
                onSaveSensorTheme(updated, applyToAllWheels)
                editingPid = null
            },
            onReset = { applyToAllWheels ->
                onResetSensorTheme(pid, applyToAllWheels)
                editingPid = null
            }
        )
    }
}
