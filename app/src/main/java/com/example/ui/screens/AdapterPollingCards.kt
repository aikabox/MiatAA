package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionState
import com.example.data.ObdPid
import com.example.data.PidStatus
import com.example.data.PollingClass
import com.example.data.PollingIntervals
import com.example.ui.MainUiState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AppIcons
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToLong

@Composable
internal fun PollingAndPidPanelCard(
    state: MainUiState,
    onSetPollingIntervals: (PollingIntervals) -> Unit,
    onSetPidPollingClass: (ObdPid, PollingClass) -> Unit,
    onResetPidPollingOverrides: () -> Unit,
    modifier: Modifier = Modifier
) {
    var panelExpanded by remember { mutableStateOf(false) }
    var pidListExpanded by remember { mutableStateOf(false) }

    val cfg = state.config
    val intervals = cfg.pollingIntervals

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { panelExpanded = !panelExpanded }
                    .testTag("toggle_polling_panel_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AppIcons.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "INTERVALLI POLLING & CLASSI PID",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "R ${intervals.fastMs}ms · M ${formatInterval(intervals.mediumMs)} · L ${formatInterval(intervals.slowMs)} · gap ${intervals.minCommandGapMs}ms",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (panelExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                    contentDescription = if (panelExpanded) "Comprimi polling e PID" else "Espandi polling e PID",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = panelExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    IntervalSliderRow(
                        title = "Rapidi (es. anticipo, farfalla, AFR)",
                        valueText = "${intervals.fastMs} ms",
                        value = intervals.fastMs.toFloat(),
                        range = 100f..1000f,
                        onValueChange = {
                            val snapped = ((it / 50f).roundToLong() * 50L).coerceIn(100L, 1000L)
                            onSetPollingIntervals(intervals.copy(fastMs = snapped))
                        },
                        testTag = "poll_fast_slider"
                    )

                    IntervalSliderRow(
                        title = "Medi (es. olio, acqua, IAT, volt)",
                        valueText = formatInterval(intervals.mediumMs),
                        value = intervals.mediumMs.toFloat(),
                        range = 400f..5000f,
                        onValueChange = {
                            val snapped = ((it / 100f).roundToLong() * 100L).coerceIn(400L, 5000L)
                            onSetPollingIntervals(intervals.copy(mediumMs = snapped))
                        },
                        testTag = "poll_medium_slider"
                    )

                    IntervalSliderRow(
                        title = "Lenti (es. TPMS gomme, carburante)",
                        valueText = formatInterval(intervals.slowMs),
                        value = intervals.slowMs.toFloat(),
                        range = 1500f..15000f,
                        onValueChange = {
                            val snapped = ((it / 500f).roundToLong() * 500L).coerceIn(1500L, 15000L)
                            onSetPollingIntervals(intervals.copy(slowMs = snapped))
                        },
                        testTag = "poll_slow_slider"
                    )

                    IntervalSliderRow(
                        title = "Pausa minima tra comandi BLE",
                        valueText = "${intervals.minCommandGapMs} ms",
                        value = intervals.minCommandGapMs.toFloat(),
                        range = 25f..150f,
                        onValueChange = {
                            val snapped = ((it / 5f).roundToLong() * 5L).coerceIn(25L, 150L)
                            onSetPollingIntervals(intervals.copy(minCommandGapMs = snapped))
                        },
                        testTag = "poll_gap_slider"
                    )

                    Text(
                        text = "Vengono letti solo i sensori effettivamente visibili sullo schermo attivo. Il grafico adatta gli FPS al sensore più rapido mostrato (max 10 fps).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "CLASSE FREQUENZA PER PID",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { pidListExpanded = !pidListExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("toggle_pid_classes_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Assegna classe a ciascun PID (${ObdPid.entries.size})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Icon(
                            imageVector = if (pidListExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                            contentDescription = if (pidListExpanded) "Comprimi lista PID" else "Espandi lista PID"
                        )
                    }

                    if (pidListExpanded) {
                        if (cfg.pidPollingOverrides.isNotEmpty()) {
                            TextButton(onClick = onResetPidPollingOverrides) {
                                Text("Ripristina classi predefinite")
                            }
                        }
                        ObdPid.entries.forEach { pid ->
                            val assigned = cfg.pollingClassFor(pid)
                            val status = state.telemetry.pidStatuses[pid] ?: PidStatus.UNKNOWN
                            val statusColor = when (status) {
                                PidStatus.SUPPORTED -> EmeraldLive
                                PidStatus.PAUSED -> AmberWarn
                                PidStatus.UNSUPPORTED -> CrimsonDanger
                                PidStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(statusColor)
                                        )
                                        Text(
                                            text = pid.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${pid.command} · ${pid.header ?: "AT"}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PollingClass.entries.forEach { cls ->
                                        FilterChip(
                                            selected = assigned == cls,
                                            onClick = { onSetPidPollingClass(pid, cls) },
                                            label = { Text(cls.label, maxLines = 1) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("pid_cls_${pid.id}_${cls.id}"),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = when (cls) {
                                                    PollingClass.FAST -> MaterialTheme.colorScheme.primaryContainer
                                                    PollingClass.MEDIUM -> AmberWarn.copy(alpha = 0.22f)
                                                    PollingClass.SLOW -> EmeraldLive.copy(alpha = 0.22f)
                                                }
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PidVerificationCard(
    state: MainUiState,
    onStartPidVerification: () -> Unit,
    onClearPidBackoff: () -> Unit,
    modifier: Modifier = Modifier
) {
    val debug = state.gattDebug
    val isConnected = state.connectionState is ConnectionState.Connected
    val supportedCount = state.telemetry.pidStatuses.values.count { it == PidStatus.SUPPORTED }
    val pausedCount = state.telemetry.pidStatuses.values.count { it == PidStatus.PAUSED }
    val unsupportedCount = state.telemetry.pidStatuses.values.count { it == PidStatus.UNSUPPORTED }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "VERIFICA PID SU AUTO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onStartPidVerification,
                    enabled = isConnected && !debug.isVerifyingPids,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("verify_pids_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (debug.isVerifyingPids) "Verifica…" else "Verifica PID", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onClearPidBackoff,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("clear_backoff_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Riprova PID", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Riprova", maxLines = 1)
                }
            }

            if (debug.isVerifyingPids && debug.verifyTotal > 0) {
                LinearProgressIndicator(
                    progress = { debug.verifyProgress.toFloat() / debug.verifyTotal.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Test in corso: ${debug.verifyProgress}/${debug.verifyTotal} sensori…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (supportedCount > 0 || pausedCount > 0 || unsupportedCount > 0) {
                Text(
                    text = "Stato PID: $supportedCount OK · $pausedCount in pausa · $unsupportedCount N/D",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pausedCount > 0) AmberWarn else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun IntervalSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun formatInterval(ms: Long): String =
    if (ms >= 1000L) String.format(java.util.Locale.US, "%.1f s", ms / 1000f) else "$ms ms"
