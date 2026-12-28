package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ConnectionState
import com.example.data.ObdPid
import com.example.data.PollingClass
import com.example.data.PollingIntervals
import com.example.ui.MainUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.AppIcons
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Runtime BLE tab: quick connect/disconnect, collapsible polling/PID panel,
 * AA display & GATT diagnostics, AT console, and saved session logs.
 */
@Composable
fun BleScreen(
    state: MainUiState,
    onConnectSaved: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onStartPidVerification: () -> Unit,
    onClearPidBackoff: () -> Unit,
    onSetPollingIntervals: (PollingIntervals) -> Unit,
    onSetPidPollingClass: (ObdPid, PollingClass) -> Unit,
    onResetPidPollingOverrides: () -> Unit,
    onReadSessionLog: (String) -> String,
    onCreateShareLogIntent: (String) -> Intent?,
    onClearSessionLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    val isConnected = state.connectionState is ConnectionState.Connected
    val isBusy = state.connectionState is ConnectionState.Connecting ||
        state.connectionState is ConnectionState.Initializing

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    Text(text = "BLE & Polling", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Frequenze adattatore, verifica PID e console AT",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    connectionState = state.connectionState,
                    isSimulationMode = state.telemetry.isSimulationMode
                )
            }
        }

        // Saved dongle quick control
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (isConnected) EmeraldLive.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isConnected) AppIcons.BluetoothConnected else AppIcons.Bluetooth,
                        contentDescription = null,
                        tint = if (isConnected) EmeraldLive else MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cfg.savedDeviceName ?: "Nessun adattatore salvato",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = cfg.savedDeviceAddress ?: "Esegui la prima scansione in Impostazioni",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    when {
                        isConnected || isBusy -> OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ble_disconnect_button"),
                            border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.7f))
                        ) {
                            Icon(AppIcons.LinkOff, contentDescription = null, tint = CrimsonDanger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Disconnetti", color = CrimsonDanger)
                        }
                        cfg.savedDeviceAddress != null -> Button(
                            onClick = onConnectSaved,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Collega")
                        }
                        else -> OutlinedButton(
                            onClick = onOpenSettingsTab,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Scegli")
                        }
                    }
                }
            }
        }

        if (state.connectionState is ConnectionState.Error) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonDanger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = state.connectionState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrimsonDanger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Collapsible unified polling intervals + PID classes panel
        item {
            PollingAndPidPanelCard(
                state = state,
                onSetPollingIntervals = onSetPollingIntervals,
                onSetPidPollingClass = onSetPidPollingClass,
                onResetPidPollingOverrides = onResetPidPollingOverrides,
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }

        // Standalone PID verification card placed right before diagnostics
        item {
            PidVerificationCard(
                state = state,
                onStartPidVerification = onStartPidVerification,
                onClearPidBackoff = onClearPidBackoff,
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }

        // GATT Inspector & AT Console Log
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DIAGNOSTICA GATT & CONSOLE AT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("HDR: ${state.gattDebug.activeHeader}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                        Text("LAT: ${state.gattDebug.avgLatencyMs}ms", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Text(
                            if (state.gattDebug.pausedCount > 0) "PAUSA: ${state.gattDebug.pausedCount}"
                            else if (state.gattDebug.isPollingIdle) "IDLE"
                            else "RX: ${state.gattDebug.notifyUuid}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = if (state.gattDebug.pausedCount > 0) CrimsonDanger else EmeraldLive
                        )
                    }
                    // Android Auto surface / visible area diagnostics
                    val disp = state.carDisplayInfo
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("ble_aa_display_diagnostics")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "DISPLAY AA (${if (disp.isSurfaceActive) "ATTIVO" else "ULTIMO"})",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (!disp.hasSurface) {
                                Text(
                                    text = "In attesa di collegamento Android Auto… (preview 800×400, vis 776×300)",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val visText = if (disp.hasVisibleArea) {
                                    "${disp.visibleWidth}×${disp.visibleHeight}  [${disp.visibleLeft},${disp.visibleTop}→${disp.visibleRight},${disp.visibleBottom}]"
                                } else {
                                    "—"
                                }
                                val stbText = if (disp.hasStableArea) {
                                    "${disp.stableWidth}×${disp.stableHeight}  [${disp.stableLeft},${disp.stableTop}→${disp.stableRight},${disp.stableBottom}]"
                                } else {
                                    "—"
                                }
                                val ratioText = if (disp.hasVisibleArea && disp.visibleHeight > 0) {
                                    val r = disp.visibleWidth.toFloat() / disp.visibleHeight.toFloat()
                                    String.format(java.util.Locale.US, "ratio %.2f (default 2.59)", r)
                                } else if (disp.surfaceHeight > 0) {
                                    val r = disp.surfaceWidth.toFloat() / disp.surfaceHeight.toFloat()
                                    String.format(java.util.Locale.US, "ratio %.2f (default 2.00)", r)
                                } else {
                                    ""
                                }
                                Text(
                                    text = "Surface: ${disp.surfaceWidth}×${disp.surfaceHeight} @ ${disp.dpi} dpi",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Visible: $visText",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = EmeraldLive
                                )
                                Text(
                                    text = "Stable:  $stbText",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (ratioText.isNotEmpty()) {
                                    Text(
                                        text = ratioText,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (state.gattDebug.recentLogs.isEmpty()) {
                                Text(
                                    text = "Nessun traffico AT ancora registrato.",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                state.gattDebug.recentLogs.take(10).forEach { line ->
                                    Text(
                                        text = line,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Automatically saved session debug logs (copy / export / view)
        item {
            SessionLogsCard(
                logs = state.sessionLogs,
                onReadLog = onReadSessionLog,
                onCreateShareIntent = onCreateShareLogIntent,
                onClearLogs = onClearSessionLogs,
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
