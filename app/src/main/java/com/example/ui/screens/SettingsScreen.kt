package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.ApkUpdateInstaller
import com.example.data.BleDeviceInfo
import com.example.data.ConnectionState
import com.example.data.ReleaseChecker
import com.example.data.UnitSystem
import com.example.data.UpdateCheckResult
import com.example.ui.MainUiState
import com.example.ui.components.SignalBars
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AppIcons
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: MainUiState,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnect: (String, String) -> Unit,
    onClearSavedDevice: () -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetDisconnectReminderEnabled: (Boolean) -> Unit,
    onSendTestNotification: () -> Boolean,
    onSelectUnits: (UnitSystem) -> Unit,
    onSetOppoInstallerMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cfg = state.config
    val isScanning = state.connectionState is ConnectionState.Scanning

    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var notifMessage by remember { mutableStateOf<String?>(null) }
    var updateState by remember { mutableStateOf<UpdateCheckResult>(UpdateCheckResult.Idle) }
    var isDownloadingApk by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var installStatus by remember { mutableStateOf<String?>(null) }
    var installIsError by remember { mutableStateOf(false) }
    var blePanelExpanded by remember { mutableStateOf(false) }
    var aaGuideExpanded by remember { mutableStateOf(false) }

    val installSource = remember(context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getInstallerPackageName(context.packageName)
            }
        }.getOrNull()
    }
    val isPlayStoreSource = installSource == "com.android.vending"

    val blePermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val hasBlePermissions = {
        val core = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        core.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val coreOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            grants[Manifest.permission.BLUETOOTH_SCAN] == true &&
                grants[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        }
        if (coreOk) {
            permissionMessage = null
            onStartScan()
        } else {
            permissionMessage = "Permessi Bluetooth necessari per rilevare l'adattatore OBD2."
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSendTestNotification()
            notifMessage = "Notifica di prova inviata."
        } else {
            notifMessage = "Permesso notifiche negato: abilitalo in Info app."
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                Text(text = "Impostazioni", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Configurazione iniziale, promemoria OBD2, guida AA e aggiornamenti",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. Collapsible "Adattatore BLE" panel (name always visible when collapsed; includes pairing, auto-reconnect & reminder)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { blePanelExpanded = !blePanelExpanded }
                            .testTag("ble_adapter_panel_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(AppIcons.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "ADATTATORE BLE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = cfg.savedDeviceName ?: "Nessun adattatore salvato",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = if (blePanelExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                            contentDescription = if (blePanelExpanded) "Comprimi adattatore BLE" else "Espandi adattatore BLE",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = blePanelExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (cfg.savedDeviceAddress != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cfg.savedDeviceName ?: "Adattatore BLE", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            cfg.savedDeviceAddress,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = onClearSavedDevice) {
                                        Icon(
                                            AppIcons.DeleteOutline,
                                            contentDescription = "Dimentica adattatore",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (isScanning) onStopScan()
                                    else if (hasBlePermissions()) {
                                        permissionMessage = null
                                        onStartScan()
                                    } else {
                                        blePermissionLauncher.launch(blePermissions)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_ble_scan_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Ferma scansione")
                                } else {
                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Cerca adattatore OBD2 BLE")
                                }
                            }

                            permissionMessage?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = CrimsonDanger)
                            }

                            if (state.discoveredDevices.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    state.discoveredDevices.forEach { device ->
                                        SettingsBleDeviceRow(
                                            device = device,
                                            isSaved = cfg.savedDeviceAddress == device.address,
                                            onClick = { onConnect(device.address, device.name) }
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Riconnessione automatica USB AA", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Collega l'adattatore appena apri MiatAA su Android Auto",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = cfg.autoReconnect,
                                    onCheckedChange = onSetAutoReconnect,
                                    modifier = Modifier.testTag("auto_reconnect_switch")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(AppIcons.Notifications, contentDescription = null, tint = AmberWarn)
                                    Column {
                                        Text("Promemoria stacco adattatore OBD2", style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "Invia notifica alla chiusura o perdita connessione BLE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = cfg.disconnectReminderEnabled,
                                    onCheckedChange = onSetDisconnectReminderEnabled,
                                    modifier = Modifier.testTag("disconnect_reminder_switch")
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val sent = onSendTestNotification()
                                        notifMessage = if (sent) "Notifica di prova inviata." else "Controlla i permessi notifiche in Info app."
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("test_disconnect_notification_button")
                            ) {
                                Text("Prova notifica promemoria")
                            }
                            notifMessage?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // 3. Unit System
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "UNITÀ DI MISURA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UnitSystem.entries.forEach { u ->
                            FilterChip(
                                selected = cfg.unitSystem == u,
                                onClick = { onSelectUnits(u) },
                                label = { Text(if (u == UnitSystem.METRIC) "Metrico (bar, °C)" else "Imperiale (psi, °F)") },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("unit_chip_${u.id}"),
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

        // 4. Android Auto Diagnostics + Collapsible Guide (default collapsed; install source ALWAYS visible; NO DHU)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, (if (isPlayStoreSource) EmeraldLive else AmberWarn).copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Collapsible header row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { aaGuideExpanded = !aaGuideExpanded }
                            .testTag("aa_guide_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(AppIcons.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "GUIDA & DIAGNOSTICA ANDROID AUTO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = if (aaGuideExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                            contentDescription = if (aaGuideExpanded) "Comprimi guida" else "Espandi guida",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Always-visible real install source indicator
                    val sourceLabel = when {
                        isPlayStoreSource -> "Installer riconosciuto: Play Store (com.android.vending)"
                        installSource.isNullOrBlank() -> "Origine attuale: file APK / sideload diretto"
                        else -> "Origine attuale: $installSource (non Play Store)"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background((if (isPlayStoreSource) EmeraldLive else AmberWarn).copy(alpha = 0.12f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = if (isPlayStoreSource) EmeraldLive else AmberWarn,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isPlayStoreSource) EmeraldLive else AmberWarn
                        )
                    }

                    AnimatedVisibility(visible = aaGuideExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Perché MiatAA non compare su Android Auto (anche su Android 13):",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Per le app di categoria Navigazione (NavigationTemplate + Surface), Google Play Services controlla l'origine dell'installazione sulle auto reali anche su Android 13 e con \"Origini sconosciute\" attivo.\n\n1. Sblocca Opzioni Sviluppatore in Android Auto (tocca 10 volte Versione).\n2. Imposta \"Modalità applicazione\" su Sviluppatore e attiva \"Origini sconosciute\".\n3. Svuota cache di Android Auto e apri MiatAA sul telefono prima di collegare il cavo.\n4. Per la prima installazione usa KingInstaller (attiva Modalità Oppo se hai Oppo/Realme/OnePlus) oppure il comando ADB qui sotto.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            CodeBlock("adb install -i \"com.android.vending\" -r MiatAA-v${BuildConfig.VERSION_NAME}-b${BuildConfig.VERSION_CODE}.apk")

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Batteria", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.parse("package:${context.packageName}")
                                                )
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Info app", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Version & GitHub Releases In-App Updater (classic KingInstaller extras + Oppo mode)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "VERSIONE E AGGIORNAMENTI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "MiatAA v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Modalità Oppo (scegli installer)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Per Oppo, Realme e OnePlus: apre il selettore per usare l'installer stock",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = cfg.oppoInstallerMode,
                            onCheckedChange = onSetOppoInstallerMode,
                            modifier = Modifier.testTag("oppo_installer_mode_switch")
                        )
                    }

                    when (val res = updateState) {
                        UpdateCheckResult.Idle -> Unit
                        UpdateCheckResult.Checking -> Text(
                            "Controllo release su github.com/aikabox/MiatAA...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        is UpdateCheckResult.UpToDate -> Text(
                            "Hai già l'ultima versione pubblicata (${res.latestTag}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldLive
                        )
                        is UpdateCheckResult.UpdateAvailable -> Text(
                            "Nuova versione disponibile: ${res.latestTag} (${res.title})",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarn
                        )
                        is UpdateCheckResult.Error -> Text(
                            res.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonDanger
                        )
                    }

                    if (isDownloadingApk) {
                        val p = downloadProgress
                        if (p != null) {
                            LinearProgressIndicator(
                                progress = { p },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }

                    installStatus?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (installIsError) CrimsonDanger else MaterialTheme.colorScheme.primary
                        )
                    }

                    val available = updateState as? UpdateCheckResult.UpdateAvailable
                    if (available?.apkUrl != null) {
                        Button(
                            onClick = {
                                if (isDownloadingApk) return@Button
                                if (!ApkUpdateInstaller.canInstallPackages(context)) {
                                    installIsError = false
                                    installStatus = "Concedi \"Installa app sconosciute\" a MiatAA, poi riprova."
                                    ApkUpdateInstaller.openUnknownSourcesSettings(context)
                                    return@Button
                                }
                                isDownloadingApk = true
                                downloadProgress = 0f
                                installIsError = false
                                installStatus = "Download ${available.apkName ?: "APK"}..."
                                scope.launch {
                                    val result = ApkUpdateInstaller.downloadApk(
                                        context = context,
                                        downloadUrl = available.apkUrl,
                                        suggestedFileName = available.apkName,
                                        onProgress = { progress -> downloadProgress = progress }
                                    )
                                    isDownloadingApk = false
                                    result.onSuccess { apkFile ->
                                        installStatus = "Avvio installazione (${if (cfg.oppoInstallerMode) "Modalità Oppo" else "classica"})..."
                                        ApkUpdateInstaller.launchKingStyleInstall(
                                            context = context,
                                            apkFile = apkFile,
                                            oppoMode = cfg.oppoInstallerMode
                                        ).onFailure { err ->
                                            installIsError = true
                                            installStatus = "Errore avvio installer: ${err.localizedMessage ?: "sconosciuto"}"
                                        }
                                    }.onFailure { err ->
                                        installIsError = true
                                        installStatus = "Download fallito: ${err.localizedMessage ?: "errore di rete"}"
                                    }
                                }
                            },
                            enabled = !isDownloadingApk,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("download_install_update_button")
                        ) {
                            Text(if (isDownloadingApk) "Download in corso..." else "Scarica e aggiorna (${available.latestTag})")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (updateState is UpdateCheckResult.Checking || isDownloadingApk) return@OutlinedButton
                                updateState = UpdateCheckResult.Checking
                                installStatus = null
                                scope.launch {
                                    updateState = ReleaseChecker.checkLatestRelease()
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("check_updates_button")
                        ) {
                            Text("Controlla aggiornamenti", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                val targetUrl = (updateState as? UpdateCheckResult.UpdateAvailable)?.releaseUrl
                                    ?: ReleaseChecker.RELEASES_URL
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("open_releases_button")
                        ) {
                            Icon(AppIcons.OpenInNew, contentDescription = "Apri GitHub Releases", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun CodeBlock(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(10.dp)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SettingsBleDeviceRow(
    device: BleDeviceInfo,
    isSaved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("settings_ble_device_${device.address}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isSaved || device.isLikelyObd) 1.5.dp else 1.dp,
            color = when {
                isSaved -> EmeraldLive
                device.isLikelyObd -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (device.isLikelyObd) {
                        Text(
                            text = "OBD2",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${device.address} · ${device.rssi} dBm",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            SignalBars(rssi = device.rssi)
        }
    }
}
