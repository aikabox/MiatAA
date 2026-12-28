package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Rect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.car.GaugeCanvasRenderer
import com.example.car.SensorHitBox
import com.example.car.SensorHitTarget
import com.example.data.CarDisplayInfo
import com.example.data.ConnectionState
import com.example.data.DashboardConfig
import com.example.data.ObdPid
import com.example.data.TelemetrySnapshot
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Pixel-accurate MZD Connect preview card backed by the exact same GaugeCanvasRenderer
 * used on Android Auto. Uses the real surface/visibleArea reported by the car when available,
 * defaulting to the measured MX-5 ND MZD Connect geometry (800×400, visible 776×300 [12,88→788,388]).
 */
@Composable
fun CarDisplayPreviewCard(
    config: DashboardConfig,
    snapshot: TelemetrySnapshot,
    connectionState: ConnectionState,
    onEditLayout: () -> Unit,
    modifier: Modifier = Modifier,
    carDisplayInfo: CarDisplayInfo = CarDisplayInfo(),
    onSensorTap: ((SensorHitTarget) -> Unit)? = null
) {
    val context = LocalContext.current
    val renderer = remember(context) { GaugeCanvasRenderer(context) }
    val dispW = carDisplayInfo.effectiveSurfaceWidth
    val dispH = carDisplayInfo.effectiveSurfaceHeight
    val visL = carDisplayInfo.effectiveVisibleLeft
    val visT = carDisplayInfo.effectiveVisibleTop
    val visR = carDisplayInfo.effectiveVisibleRight
    val visB = carDisplayInfo.effectiveVisibleBottom
    val renderTop = if (config.expandIntoTopArea && visT > 12) 12 else visT
    val visW = carDisplayInfo.effectiveVisibleWidth
    val renderH = (visB - renderTop).coerceAtLeast(1)

    val previewBitmap = remember(dispW, dispH) { Bitmap.createBitmap(dispW, dispH, Bitmap.Config.ARGB_8888) }
    val previewCanvas = remember(previewBitmap) { AndroidCanvas(previewBitmap) }
    val visibleRect = remember(visL, visT, visR, visB) { Rect(visL, visT, visR, visB) }
    val hitBoxes = remember { mutableListOf<SensorHitBox>() }
    val surfaceAspect = (dispW.toFloat() / dispH.toFloat()).coerceIn(1.2f, 3.2f)
    val topInsetFraction = (visT.toFloat() / dispH.toFloat()).coerceIn(0f, 0.45f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0A0F17),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (snapshot.isSimulationMode) {
                AmberWarn.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    val fps = config.estimatedMaxFps()
                    val fpsText = if (kotlin.math.abs(fps - kotlin.math.round(fps)) < 0.05f) {
                        "${kotlin.math.round(fps).toInt()} fps"
                    } else {
                        String.format(java.util.Locale.US, "%.1f fps", fps)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "AA ${dispW}×${dispH} · VIS ${visW}×${renderH}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "· ~$fpsText",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = EmeraldLive,
                            modifier = Modifier.testTag("preview_estimated_fps")
                        )
                    }
                    Text(
                        text = if (onSensorTap != null) {
                            "${config.activePage.label.uppercase()} · TOCCA UN SENSORE"
                        } else {
                            config.activePage.label.uppercase()
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onEditLayout,
                    modifier = Modifier.testTag("edit_layout_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Modifica opzioni layout",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .border(1.dp, Color(0xFF1F2B3D), RoundedCornerShape(14.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(surfaceAspect)
                        .background(Color.Black)
                        .then(
                            if (onSensorTap != null) {
                                Modifier
                                    .pointerInput(onSensorTap, dispW, dispH, visL, renderTop, visR, visB) {
                                        detectTapGestures { offset ->
                                            if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                                            val cx = offset.x / size.width.toFloat() * dispW.toFloat()
                                            val cy = offset.y / size.height.toFloat() * dispH.toFloat()
                                            if (cx < visL || cx > visR || cy < renderTop || cy > visB) return@detectTapGestures
                                            val hit = hitBoxes
                                                .filter { it.rect.contains(cx, cy) }
                                                .minByOrNull { it.rect.width() * it.rect.height() }
                                            hit?.let { onSensorTap(it.target) }
                                        }
                                    }
                                    .testTag("aa_interactive_preview")
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        renderer.render(
                            canvas = previewCanvas,
                            width = dispW,
                            height = dispH,
                            visibleArea = visibleRect,
                            config = config,
                            snapshot = snapshot,
                            connectionState = connectionState,
                            isDarkMode = true,
                            outHitBoxes = if (onSensorTap != null) hitBoxes else null
                        )
                        snapshot.timestampMs.let {
                            drawImage(
                                image = previewBitmap.asImageBitmap(),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt())
                            )
                        }
                        // Subtle preview-only guide showing the real reserved AA visible area insets
                        if (topInsetFraction > 0.01f) {
                            val yLine = size.height * topInsetFraction
                            if (!config.expandIntoTopArea) {
                                drawRect(
                                    color = Color(0x66121A26),
                                    topLeft = androidx.compose.ui.geometry.Offset.Zero,
                                    size = androidx.compose.ui.geometry.Size(size.width, yLine)
                                )
                            }
                            drawLine(
                                color = if (config.expandIntoTopArea) Color(0x4447607E) else Color(0x5547607E),
                                start = androidx.compose.ui.geometry.Offset(0f, yLine),
                                end = androidx.compose.ui.geometry.Offset(size.width, yLine),
                                strokeWidth = 1f,
                                pathEffect = if (config.expandIntoTopArea) {
                                    androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                } else {
                                    null
                                }
                            )
                        }
                    }
                    if (topInsetFraction > 0.08f && !config.expandIntoTopArea) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "AREA FRECCE / COMANDI AA (${visT} px)",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 8.sp,
                                color = Color(0xFF6B7F98)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(Color(0xE610141A)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "BARRA ANDROID AUTO",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.sp,
                        color = Color(0xFF5D6C80)
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPill(
    connectionState: ConnectionState,
    isSimulationMode: Boolean,
    modifier: Modifier = Modifier
) {
    val (color, label) = when {
        isSimulationMode -> AmberWarn to "Demo"
        connectionState is ConnectionState.Connected -> EmeraldLive to "BLE Live"
        connectionState is ConnectionState.Initializing -> MaterialTheme.colorScheme.primary to "Init ELM"
        connectionState is ConnectionState.Connecting -> MaterialTheme.colorScheme.primary to "Connessione..."
        connectionState is ConnectionState.Scanning -> MaterialTheme.colorScheme.primary to "Scansione..."
        connectionState is ConnectionState.Error -> CrimsonDanger to "Errore BLE"
        else -> MaterialTheme.colorScheme.onSurfaceVariant to "BLE Off"
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.5f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TelemetryReadoutTile(
    pid: ObdPid,
    config: DashboardConfig,
    snapshot: TelemetrySnapshot,
    modifier: Modifier = Modifier,
    subtitleOverride: String? = null,
    useGraphColor: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val theme = config.themeFor(pid)
    val raw = snapshot.values[pid]
    val peak = snapshot.peaks[pid]
    val mutedArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val accentColor = Color(
        if (useGraphColor) theme.graphColorArgb
        else theme.resolveColor(raw, mutedArgb)
    )
    val isDanger = !useGraphColor && theme.isDanger(raw)
    val progress = theme.progressFraction(raw)

    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Surface(
        modifier = modifier.then(clickModifier),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (isDanger) accentColor.copy(alpha = 0.65f)
            else if (useGraphColor) accentColor.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (useGraphColor) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(accentColor))
                    }
                    Text(
                        text = pid.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Text(
                    text = pid.unitFor(config.unitSystem),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = pid.formatValue(raw, config.unitSystem),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = if (raw != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitleOverride
                    ?: if (peak != null) "Picco: ${pid.formatValue(peak, config.unitSystem)} ${pid.unitFor(config.unitSystem)}"
                    else pid.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SignalBars(
    rssi: Int,
    modifier: Modifier = Modifier
) {
    val activeBars = when {
        rssi >= -60 -> 4
        rssi >= -72 -> 3
        rssi >= -84 -> 2
        else -> 1
    }
    val barColor = when (activeBars) {
        4, 3 -> EmeraldLive
        2 -> AmberWarn
        else -> CrimsonDanger
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 1..4) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((5 + i * 4).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i <= activeBars) barColor else MaterialTheme.colorScheme.outline)
            )
        }
    }
}
