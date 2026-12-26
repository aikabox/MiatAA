package com.example.ble

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.SessionLogSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight rotating debug logger saved in internal storage (filesDir/logs/).
 * Keeps up to [MAX_FILES] recent driving sessions, each capped at [MAX_BYTES_PER_FILE],
 * requiring zero storage permissions and exporting cleanly via FileProvider / clipboard.
 */
class SessionLogger(private val context: Context) {

    private val logsDir: File = File(context.filesDir, "logs").apply { mkdirs() }
    private val lock = Any()

    private var activeFile: File? = null
    private var activeBytes: Long = 0L
    private var truncatedNotified: Boolean = false

    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val fileStampFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
    private val displayFmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

    private val _savedLogs = MutableStateFlow<List<SessionLogSummary>>(emptyList())
    val savedLogs: StateFlow<List<SessionLogSummary>> = _savedLogs.asStateFlow()

    init {
        refreshList()
    }

    fun startSession(deviceName: String, deviceAddress: String, extraHeader: String) {
        synchronized(lock) {
            logsDir.mkdirs()
            val stamp = fileStampFmt.format(Date())
            val file = File(logsDir, "session_$stamp.txt")
            activeFile = file
            activeBytes = 0L
            truncatedNotified = false
            val header = buildString {
                appendLine("=== MiatAA v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) ===")
                appendLine("Avvio: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
                appendLine("Telefono: ${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})")
                appendLine("Adattatore: $deviceName ($deviceAddress)")
                if (extraHeader.isNotBlank()) appendLine(extraHeader)
                appendLine("=============================================")
            }
            writeRawLocked(header)
            pruneOldFilesLocked()
        }
        refreshList()
    }

    fun logEvent(category: String, message: String) {
        synchronized(lock) {
            val file = activeFile ?: return
            if (activeBytes >= MAX_BYTES_PER_FILE) {
                if (!truncatedNotified) {
                    truncatedNotified = true
                    runCatching { file.appendText("\n[LOG TRONCATO: limite ${MAX_BYTES_PER_FILE / 1024} KB raggiunto]\n") }
                }
                return
            }
            val line = "${timeFmt.format(Date())} [$category] $message\n"
            writeRawLocked(line)
        }
    }

    fun endSession(reason: String) {
        synchronized(lock) {
            if (activeFile != null) {
                val line = "${timeFmt.format(Date())} [SESSION] Chiusa ($reason)\n"
                writeRawLocked(line)
                activeFile = null
                activeBytes = 0L
                truncatedNotified = false
            }
        }
        refreshList()
    }

    fun refreshList() {
        val list = synchronized(lock) {
            logsDir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }
                ?.sortedByDescending { it.lastModified() }
                ?.map { f ->
                    SessionLogSummary(
                        fileName = f.name,
                        timestampLabel = formatFileLabel(f),
                        sizeBytes = f.length()
                    )
                }
                ?: emptyList()
        }
        _savedLogs.value = list
    }

    fun readLogText(fileName: String): String {
        val file = safeResolve(fileName) ?: return ""
        return runCatching {
            if (file.exists()) file.readText(Charsets.UTF_8) else ""
        }.getOrDefault("")
    }

    fun createShareIntent(fileName: String): Intent? {
        val file = safeResolve(fileName) ?: return null
        if (!file.exists()) return null
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull() ?: return null
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "MiatAA log ${file.name}")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            val activeName = activeFile?.name
            logsDir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }?.forEach { f ->
                if (f.name != activeName) {
                    runCatching { f.delete() }
                } else {
                    runCatching { f.writeText("") }
                    activeBytes = 0L
                    truncatedNotified = false
                }
            }
        }
        refreshList()
    }

    private fun safeResolve(fileName: String): File? {
        val clean = File(fileName).name
        if (clean.isBlank() || !clean.endsWith(".txt")) return null
        val resolved = File(logsDir, clean)
        return if (resolved.parentFile?.canonicalPath == logsDir.canonicalPath) resolved else null
    }

    private fun writeRawLocked(text: String) {
        val file = activeFile ?: return
        val bytes = text.toByteArray(Charsets.UTF_8)
        runCatching {
            file.appendBytes(bytes)
            activeBytes += bytes.size
        }
    }

    private fun pruneOldFilesLocked() {
        val files = logsDir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (files.size > MAX_FILES) {
            files.drop(MAX_FILES).forEach { runCatching { it.delete() } }
        }
    }

    private fun formatFileLabel(file: File): String =
        displayFmt.format(Date(file.lastModified()))

    companion object {
        private const val MAX_FILES = 5
        private const val MAX_BYTES_PER_FILE = 512L * 1024L
    }
}
