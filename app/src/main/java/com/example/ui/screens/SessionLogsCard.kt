package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SessionLogSummary
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
internal fun SessionLogsCard(
    logs: List<SessionLogSummary>,
    onReadLog: (String) -> String,
    onCreateShareIntent: (String) -> Intent?,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var previewTitle by remember { mutableStateOf<String?>(null) }
    var previewText by remember { mutableStateOf("") }
    var previewFileName by remember { mutableStateOf<String?>(null) }

    fun copyTextToClipboard(label: String, text: String) {
        if (text.isBlank()) {
            Toast.makeText(context, "Log vuoto", Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Log copiato negli appunti", Toast.LENGTH_SHORT).show()
    }

    fun shareLog(fileName: String) {
        val intent = onCreateShareIntent(fileName)
        if (intent == null) {
            Toast.makeText(context, "Impossibile esportare il log", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Esporta log MiatAA"))
        }.onFailure {
            Toast.makeText(context, "Nessuna app disponibile per la condivisione", Toast.LENGTH_SHORT).show()
        }
    }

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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LOG SESSIONI SALVATI (DEBUG)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Salva automaticamente le ultime 5 sessioni BLE",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = onClearLogs,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("clear_session_logs_button")
                    ) {
                        Text("Svuota", color = CrimsonDanger)
                    }
                }
            }

            if (logs.isEmpty()) {
                Text(
                    text = "Nessuna sessione registrata finora.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                logs.forEach { entry ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.fileName,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${entry.timestampLabel} · ${formatSize(entry.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        previewFileName = entry.fileName
                                        previewTitle = entry.fileName
                                        previewText = onReadLog(entry.fileName)
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Apri", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { copyTextToClipboard(entry.fileName, onReadLog(entry.fileName)) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Copia", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { shareLog(entry.fileName) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Esporta", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (previewTitle != null) {
        AlertDialog(
            onDismissRequest = { previewTitle = null },
            title = {
                Text(
                    text = previewTitle ?: "",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                val vScroll = rememberScrollState()
                val hScroll = rememberScrollState()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 380.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .verticalScroll(vScroll)
                        .horizontalScroll(hScroll)
                        .padding(10.dp)
                ) {
                    Text(
                        text = previewText.ifBlank { "File vuoto." },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val fn = previewFileName
                        if (fn != null) shareLog(fn)
                    }
                ) {
                    Text("Esporta")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { copyTextToClipboard(previewTitle ?: "log", previewText) }
                    ) {
                        Text("Copia")
                    }
                    TextButton(onClick = { previewTitle = null }) {
                        Text("Chiudi")
                    }
                }
            }
        )
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}
