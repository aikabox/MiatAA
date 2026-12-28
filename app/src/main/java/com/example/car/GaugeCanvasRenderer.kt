package com.example.car

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.ConnectionState
import com.example.data.DashboardConfig
import com.example.data.DashboardPage
import com.example.data.GaugeSlotConfig
import com.example.data.GraphLineStyle
import com.example.data.ObdPid
import com.example.data.TelemetrySnapshot
import com.example.data.UnitSystem
import com.example.data.ValuesGridLayout
import com.example.data.WheelMetric
import kotlin.math.min

/**
 * Pure black (#000000), high-contrast telemetry renderer calibrated for the
 * Mazda MX-5 ND2 7" MZD Connect display (800x480).
 *
 * All colors and 2/3-band thresholds come uniformly from config.themeFor(pid).
 *
 * Supports 3 customizable layouts:
 * 1. TOP_VIEW: Real Machine Gray MX-5 ND photo, optional IAT (mid-left), optional Battery Voltage
 *    (bottom-left aligned with FL wheel), optional Hood sensor (Oil or Coolant), 4 wheels
 *    (Pressure / Temp / Speed — NO colored status bars above/below the wheels).
 * 2. VALUES: 1 to 6 customizable numeric cards with progress bars colored by global SensorTheme.
 * 3. GRAPH: Live multi-trace oscilloscope with 1 to 4 lines colored by global SensorTheme.
 */
sealed interface SensorHitTarget {
    data object Hood : SensorHitTarget
    data object IntakeTemp : SensorHitTarget
    data object BatteryVoltage : SensorHitTarget
    data class Wheel(val corner: String) : SensorHitTarget
    data class ValueSlot(val slotIndex: Int) : SensorHitTarget
    data class GraphValue(val slotIndex: Int) : SensorHitTarget
}

data class SensorHitBox(val rect: RectF, val target: SensorHitTarget)

class GaugeCanvasRenderer(context: Context? = null) {

    private val displayTypeface: Typeface = context?.let {
        runCatching { ResourcesCompat.getFont(it, R.font.space_grotesk) }.getOrNull()
    } ?: Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private val monoTypeface: Typeface = context?.let {
        runCatching { ResourcesCompat.getFont(it, R.font.jetbrains_mono) }.getOrNull()
    } ?: Typeface.MONOSPACE

    private val mx5RealBitmap: Bitmap? = context?.let {
        runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeResource(it.resources, R.drawable.mx5_nd_real_topdown, opts)
        }.getOrNull()
    }

    private val colorBg = Color.BLACK
    private val colorPrimary = 0xFF00E5FF.toInt()
    private val colorOk = 0xFF00E676.toInt()
    private val colorWarn = 0xFFFFB300.toInt()
    private val colorDanger = 0xFFFF3D57.toInt()
    private val colorMuted = 0xFF4B596C.toInt()
    private val colorSurface = 0xFF0E131B.toInt()
    private val colorDivider = 0xFF263140.toInt()

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val leftTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.LEFT }
    private val rightTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }

    private val rectF = RectF()
    private val carRect = RectF()
    private val graphPath = Path()
    private val graphFillPath = Path()
    private val pathEffects: Map<GraphLineStyle, DashPathEffect?> = GraphLineStyle.entries.associateWith { style ->
        style.dashIntervals?.let { DashPathEffect(it, 0f) }
    }

    fun render(
        canvas: Canvas,
        width: Int,
        height: Int,
        visibleArea: Rect?,
        config: DashboardConfig,
        snapshot: TelemetrySnapshot,
        connectionState: ConnectionState,
        @Suppress("UNUSED_PARAMETER") isDarkMode: Boolean,
        outHitBoxes: MutableList<SensorHitBox>? = null
    ) {
        outHitBoxes?.clear()
        if (width <= 0 || height <= 0) return

        canvas.drawColor(colorBg)

        val left = (visibleArea?.left ?: 0).coerceIn(0, width)
        val rawTop = (visibleArea?.top ?: 0).coerceIn(0, height)
        val top = if (config.expandIntoTopArea && rawTop > 12) 12 else rawTop
        val right = (visibleArea?.right ?: width).coerceIn(left + 1, width)
        val bottom = (visibleArea?.bottom ?: height).coerceIn(top + 1, height)

        val padX = (right - left) * 0.025f
        val padY = (bottom - top) * 0.028f

        when (config.activePage) {
            DashboardPage.TOP_VIEW -> drawMx5PhotoView(
                canvas = canvas,
                left = left + padX,
                top = top + padY,
                right = right - padX,
                bottom = bottom - padY,
                config = config,
                snapshot = snapshot,
                connectionState = connectionState,
                outHitBoxes = outHitBoxes
            )

            DashboardPage.VALUES -> drawValuesLayout(
                canvas = canvas,
                left = left + padX,
                top = top + padY,
                right = right - padX,
                bottom = bottom - padY,
                config = config,
                snapshot = snapshot,
                connectionState = connectionState,
                outHitBoxes = outHitBoxes
            )

            DashboardPage.GRAPH -> drawHighContrastGraph(
                canvas = canvas,
                left = left + padX,
                top = top + padY,
                right = right - padX,
                bottom = bottom - padY,
                config = config,
                snapshot = snapshot,
                connectionState = connectionState,
                outHitBoxes = outHitBoxes
            )
        }
    }

    private fun drawMx5PhotoView(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        config: DashboardConfig,
        snapshot: TelemetrySnapshot,
        connectionState: ConnectionState,
        outHitBoxes: MutableList<SensorHitBox>?
    ) {
        val cw = right - left
        val ch = bottom - top
        val midY = top + ch * 0.50f

        drawMinimalStatusMarker(canvas, right, top, snapshot, connectionState)

        val hasRightColumn = config.showIntakeTemp || config.showBatteryVoltage
        val hasThreeMetrics = config.wheelMetrics.size >= 3
        val tpmsBandH = if (hasThreeMetrics) {
            (ch * 0.24f).coerceIn(70f, 124f)
        } else {
            (ch * 0.195f).coerceIn(54f, 102f)
        }
        val rightReserveW = if (hasRightColumn) (cw * 0.205f).coerceIn(104f, 178f) else cw * 0.03f
        val leftMarginW = cw * 0.03f

        val maxCarH = (ch - tpmsBandH * 2f).coerceAtLeast(100f)
        val maxCarW = (cw - rightReserveW - leftMarginW).coerceAtLeast(180f)

        val bmp = mx5RealBitmap
        val aspect = if (bmp != null && bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else (652f / 310f)
        val carW: Float
        val carH: Float
        if (maxCarW / maxCarH > aspect) {
            carH = maxCarH
            carW = carH * aspect
        } else {
            carW = maxCarW
            carH = carW / aspect
        }

        val carRegionLeft = left + leftMarginW
        val carRegionRight = right - rightReserveW
        val carRegionCenterX = carRegionLeft + (carRegionRight - carRegionLeft) * 0.50f
        carRect.set(carRegionCenterX - carW * 0.5f, midY - carH * 0.5f, carRegionCenterX + carW * 0.5f, midY + carH * 0.5f)

        if (bmp != null && !bmp.isRecycled) {
            canvas.save()
            canvas.rotate(180f, carRect.centerX(), carRect.centerY())
            canvas.drawBitmap(bmp, null, carRect, bitmapPaint)
            canvas.restore()
        }

        // Exact normalized coordinates measured on trimmed 652x310 MX-5 ND cutout rotated 180° (nose pointing right)
        val frontWheelX = carRect.left + carW * 0.79f
        val rearWheelX = carRect.left + carW * 0.20f
        val hoodCx = carRect.left + carW * 0.805f

        val topWheelTextY = top + (carRect.top - top) * 0.48f
        val botWheelTextY = carRect.bottom + (bottom - carRect.bottom) * 0.52f

        // 1. Optional Mid-Right sensor — in front of the nose (keeps top-right AA arrow area clear)
        val nowMs = System.currentTimeMillis()
        val rightCx = right - rightReserveW * 0.48f
        val rightMaxTextW = (rightReserveW * 0.94f).coerceAtLeast(64f)
        if (config.showIntakeTemp) {
            val pid = config.topViewLeftMidPid
            val raw = snapshot.values[pid]
            val stale = snapshot.isPidStale(pid, config, nowMs)
            val baseColor = config.themeFor(pid).resolveColor(raw, colorMuted)
            val color = if (stale && raw != null) withAlpha(baseColor, 115) else baseColor
            val str = formatCompactTopViewValue(pid, raw, config.unitSystem)
            val baseSize = (ch * 0.145f).coerceIn(28f, 68f)

            val drawn = drawTopViewSensorWithIcon(
                canvas = canvas,
                pid = pid,
                valueStr = str,
                cx = rightCx,
                cy = midY,
                maxWidth = rightMaxTextW,
                preferredTextSize = baseSize,
                minTextSize = 18f,
                color = color,
                withShadow = false
            )
            if (stale && raw != null) {
                fillPaint.color = colorWarn
                canvas.drawCircle((drawn.right + 7f).coerceAtMost(right - 5f), midY - drawn.height() * 0.25f, 4f, fillPaint)
            }

            val halfW = maxOf(drawn.width() * 0.5f + 16f, rightReserveW * 0.48f)
            val halfH = maxOf(drawn.height() * 0.7f + 12f, 36f)
            outHitBoxes?.add(SensorHitBox(RectF(rightCx - halfW, midY - halfH, rightCx + halfW, midY + halfH), SensorHitTarget.IntakeTemp))
        }

        // 2. Optional Bottom-Right sensor — aligned with Front-Right wheel
        if (config.showBatteryVoltage) {
            val pid = config.topViewLeftBottomPid
            val raw = snapshot.values[pid]
            val stale = snapshot.isPidStale(pid, config, nowMs)
            val baseColor = config.themeFor(pid).resolveColor(raw, colorMuted)
            val color = if (stale && raw != null) withAlpha(baseColor, 115) else baseColor
            val str = formatCompactTopViewValue(pid, raw, config.unitSystem)
            val baseSize = (ch * 0.095f).coerceIn(20f, 38f)

            val drawn = drawTopViewSensorWithIcon(
                canvas = canvas,
                pid = pid,
                valueStr = str,
                cx = rightCx,
                cy = botWheelTextY,
                maxWidth = rightMaxTextW,
                preferredTextSize = baseSize,
                minTextSize = 16f,
                color = color,
                withShadow = false
            )
            if (stale && raw != null) {
                fillPaint.color = colorWarn
                canvas.drawCircle((drawn.right + 6f).coerceAtMost(right - 5f), botWheelTextY - drawn.height() * 0.2f, 3.5f, fillPaint)
            }

            val halfW = maxOf(drawn.width() * 0.5f + 14f, rightReserveW * 0.48f)
            val halfH = maxOf(drawn.height() * 0.85f + 10f, 32f)
            outHitBoxes?.add(SensorHitBox(RectF(rightCx - halfW, botWheelTextY - halfH, rightCx + halfW, botWheelTextY + halfH), SensorHitTarget.BatteryVoltage))
        }

        // 3. Optional Hood Sensor — drawn directly on the car image (no pill), +10% wider centered bounds
        if (config.showHoodSensor) {
            val hoodPid = config.topViewHoodPid
            val hoodRaw = snapshot.values[hoodPid]
            val hoodStale = snapshot.isPidStale(hoodPid, config, nowMs)
            val baseHoodColor = config.themeFor(hoodPid).resolveColor(hoodRaw, colorMuted)
            val hoodColor = if (hoodStale && hoodRaw != null) withAlpha(baseHoodColor, 125) else baseHoodColor
            val hoodStr = formatCompactTopViewValue(hoodPid, hoodRaw, config.unitSystem)

            val hoodW = (carW * 0.255f).coerceIn(82f, 170f) * 1.10f
            val hoodH = (carH * 0.35f).coerceIn(52f, 108f) * 1.10f
            val baseSize = (hoodH * 0.58f).coerceIn(26f, 64f)

            val drawn = drawTopViewSensorWithIcon(
                canvas = canvas,
                pid = hoodPid,
                valueStr = hoodStr,
                cx = hoodCx,
                cy = midY,
                maxWidth = hoodW,
                preferredTextSize = baseSize,
                minTextSize = 18f,
                color = hoodColor,
                withShadow = true
            )
            if (hoodStale && hoodRaw != null) {
                fillPaint.color = colorWarn
                canvas.drawCircle(drawn.right + 7f, midY - drawn.height() * 0.28f, 4f, fillPaint)
            }

            outHitBoxes?.add(
                SensorHitBox(
                    RectF(hoodCx - hoodW * 0.5f, midY - hoodH * 0.5f, hoodCx + hoodW * 0.5f, midY + hoodH * 0.5f),
                    SensorHitTarget.Hood
                )
            )
        }

        // 4. Four Wheel Values — nose points right so left side (FL/RL) is on top, right side (FR/RR) on bottom
        val wheelBoxHalfW = (carW * 0.22f).coerceIn(68f, 130f)
        val wheelBoxHalfH = (tpmsBandH * 0.55f).coerceIn(30f, 68f)
        drawWheelMetricsBlock(
            canvas, frontWheelX, topWheelTextY, ch,
            ObdPid.TPMS_FL_P, ObdPid.TPMS_FL_T, ObdPid.WHEEL_SPD_FL,
            config, snapshot
        )
        outHitBoxes?.add(SensorHitBox(RectF(frontWheelX - wheelBoxHalfW, topWheelTextY - wheelBoxHalfH, frontWheelX + wheelBoxHalfW, topWheelTextY + wheelBoxHalfH), SensorHitTarget.Wheel("FL")))

        drawWheelMetricsBlock(
            canvas, frontWheelX, botWheelTextY, ch,
            ObdPid.TPMS_FR_P, ObdPid.TPMS_FR_T, ObdPid.WHEEL_SPD_FR,
            config, snapshot
        )
        outHitBoxes?.add(SensorHitBox(RectF(frontWheelX - wheelBoxHalfW, botWheelTextY - wheelBoxHalfH, frontWheelX + wheelBoxHalfW, botWheelTextY + wheelBoxHalfH), SensorHitTarget.Wheel("FR")))

        drawWheelMetricsBlock(
            canvas, rearWheelX, topWheelTextY, ch,
            ObdPid.TPMS_RL_P, ObdPid.TPMS_RL_T, ObdPid.WHEEL_SPD_RL,
            config, snapshot
        )
        outHitBoxes?.add(SensorHitBox(RectF(rearWheelX - wheelBoxHalfW, topWheelTextY - wheelBoxHalfH, rearWheelX + wheelBoxHalfW, topWheelTextY + wheelBoxHalfH), SensorHitTarget.Wheel("RL")))

        drawWheelMetricsBlock(
            canvas, rearWheelX, botWheelTextY, ch,
            ObdPid.TPMS_RR_P, ObdPid.TPMS_RR_T, ObdPid.WHEEL_SPD_RR,
            config, snapshot
        )
        outHitBoxes?.add(SensorHitBox(RectF(rearWheelX - wheelBoxHalfW, botWheelTextY - wheelBoxHalfH, rearWheelX + wheelBoxHalfW, botWheelTextY + wheelBoxHalfH), SensorHitTarget.Wheel("RR")))
    }

    private fun drawWheelMetricsBlock(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        containerH: Float,
        pressurePid: ObdPid,
        tempPid: ObdPid,
        speedPid: ObdPid,
        config: DashboardConfig,
        snapshot: TelemetrySnapshot
    ) {
        val metrics = config.wheelMetrics.ifEmpty { WheelMetric.DEFAULT_SET }
        val items = mutableListOf<Triple<String, Int, Float>>()
        val nowMs = System.currentTimeMillis()
        var anyStale = false

        if (WheelMetric.PRESSURE in metrics) {
            val raw = snapshot.values[pressurePid]
            val stale = snapshot.isPidStale(pressurePid, config, nowMs)
            if (stale && raw != null) anyStale = true
            val str = pressurePid.formatValue(raw, config.unitSystem)
            val baseCol = config.themeFor(pressurePid).resolveColor(raw, colorMuted)
            val col = if (stale && raw != null) withAlpha(baseCol, 110) else baseCol
            items.add(Triple(str, col, 1.0f))
        }
        if (WheelMetric.TEMPERATURE in metrics) {
            val raw = snapshot.values[tempPid]
            val stale = snapshot.isPidStale(tempPid, config, nowMs)
            if (stale && raw != null) anyStale = true
            val str = if (raw != null) "${tempPid.formatValue(raw, config.unitSystem)}°" else "--°"
            val baseCol = config.themeFor(tempPid).resolveColor(raw, colorMuted)
            val col = if (stale && raw != null) withAlpha(baseCol, 110) else baseCol
            items.add(Triple(str, col, if (metrics.size == 1) 1.0f else 0.78f))
        }
        if (WheelMetric.SPEED in metrics) {
            val raw = snapshot.values[speedPid]
            val stale = snapshot.isPidStale(speedPid, config, nowMs)
            if (stale && raw != null) anyStale = true
            val unitSuffix = if (config.unitSystem == UnitSystem.IMPERIAL) "mph" else "km/h"
            val str = if (metrics.size == 1) {
                "${speedPid.formatValue(raw, config.unitSystem)} $unitSuffix"
            } else {
                speedPid.formatValue(raw, config.unitSystem)
            }
            val baseCol = config.themeFor(speedPid).resolveColor(raw, colorMuted)
            val col = if (stale && raw != null) withAlpha(baseCol, 110) else baseCol
            items.add(Triple(str, col, if (metrics.size == 1) 0.92f else 0.78f))
        }

        if (items.size <= 2) {
            val baseSize = if (items.size == 1) {
                (containerH * 0.13f).coerceIn(24f, 54f)
            } else {
                (containerH * 0.12f).coerceIn(22f, 48f)
            }
            val gap = (containerH * 0.028f).coerceIn(8f, 16f)
            drawHorizontalMetricRow(canvas, cx, cy, baseSize, gap, items)
        } else {
            val topSize = (containerH * 0.09f).coerceIn(18f, 36f)
            val botSize = (containerH * 0.074f).coerceIn(15f, 28f)
            val rowGap = (containerH * 0.052f).coerceIn(15f, 24f)
            val colGap = (containerH * 0.024f).coerceIn(8f, 14f)

            drawHorizontalMetricRow(canvas, cx, cy - rowGap * 0.55f, topSize, colGap, items.take(2))
            val spdRaw = snapshot.values[speedPid]
            val spdStale = snapshot.isPidStale(speedPid, config, nowMs)
            val unitSuffix = if (config.unitSystem == UnitSystem.IMPERIAL) "mph" else "km/h"
            val spdText = "${speedPid.formatValue(spdRaw, config.unitSystem)} $unitSuffix"
            val baseSpdCol = config.themeFor(speedPid).resolveColor(spdRaw, colorMuted)
            textPaint.typeface = monoTypeface
            textPaint.textSize = botSize
            textPaint.color = if (spdStale && spdRaw != null) withAlpha(baseSpdCol, 110) else baseSpdCol
            canvas.drawText(spdText, cx, cy + rowGap * 0.85f, textPaint)
        }
        if (anyStale) {
            fillPaint.color = colorWarn
            canvas.drawCircle(cx + (containerH * 0.14f).coerceAtLeast(38f), cy - (containerH * 0.045f).coerceAtLeast(10f), 3.5f, fillPaint)
        }
    }

    private fun drawHorizontalMetricRow(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        baseSize: Float,
        gap: Float,
        items: List<Triple<String, Int, Float>>
    ) {
        textPaint.typeface = monoTypeface
        val widths = items.map { (str, _, scale) ->
            textPaint.textSize = baseSize * scale
            textPaint.measureText(str)
        }
        val totalW = widths.sum() + gap * (items.size - 1).coerceAtLeast(0)
        var cursorX = cx - totalW * 0.5f

        leftTextPaint.typeface = monoTypeface
        items.forEachIndexed { idx, (str, color, scale) ->
            val ts = baseSize * scale
            leftTextPaint.textSize = ts
            leftTextPaint.color = color
            canvas.drawText(str, cursorX, cy + baseSize * 0.34f, leftTextPaint)
            cursorX += widths[idx] + gap
        }
    }

    private fun drawValuesLayout(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        config: DashboardConfig,
        snapshot: TelemetrySnapshot,
        connectionState: ConnectionState,
        outHitBoxes: MutableList<SensorHitBox>?
    ) {
        drawMinimalStatusMarker(canvas, right, top, snapshot, connectionState)
        val totalW = right - left
        val totalH = bottom - top
        val gap = min(totalW, totalH) * 0.032f

        when (config.valuesGridLayout) {
            ValuesGridLayout.SINGLE -> {
                val cardW = totalW * 0.84f
                val cardH = totalH * 0.84f
                val x = left + (totalW - cardW) * 0.5f
                val y = top + (totalH - cardH) * 0.5f
                drawSchematicCard(canvas, x, y, cardW, cardH, config.slotFor(0), config, snapshot)
                outHitBoxes?.add(SensorHitBox(RectF(x, y, x + cardW, y + cardH), SensorHitTarget.ValueSlot(0)))
            }

            ValuesGridLayout.ROW_1X2 -> {
                val cellW = (totalW - gap) * 0.5f
                drawSchematicCard(canvas, left, top, cellW, totalH, config.slotFor(0), config, snapshot)
                outHitBoxes?.add(SensorHitBox(RectF(left, top, left + cellW, top + totalH), SensorHitTarget.ValueSlot(0)))
                drawSchematicCard(canvas, left + cellW + gap, top, cellW, totalH, config.slotFor(1), config, snapshot)
                outHitBoxes?.add(SensorHitBox(RectF(left + cellW + gap, top, left + cellW * 2f + gap, top + totalH), SensorHitTarget.ValueSlot(1)))
            }

            ValuesGridLayout.TWO_PLUS_ONE -> {
                val cellW = (totalW - gap) * 0.5f
                val cellH = (totalH - gap) * 0.5f
                drawSchematicCard(canvas, left, top, cellW, cellH, config.slotFor(0), config, snapshot)
                outHitBoxes?.add(SensorHitBox(RectF(left, top, left + cellW, top + cellH), SensorHitTarget.ValueSlot(0)))
                drawSchematicCard(canvas, left + cellW + gap, top, cellW, cellH, config.slotFor(1), config, snapshot)
                outHitBoxes?.add(SensorHitBox(RectF(left + cellW + gap, top, left + cellW * 2f + gap, top + cellH), SensorHitTarget.ValueSlot(1)))
                drawSchematicCard(canvas, left, top + cellH + gap, totalW, cellH, config.slotFor(2), config, snapshot)
                outHitBoxes?.add(SensorHitBox(RectF(left, top + cellH + gap, left + totalW, top + cellH * 2f + gap), SensorHitTarget.ValueSlot(2)))
            }

            ValuesGridLayout.GRID_2X2 -> {
                val cellW = (totalW - gap) * 0.5f
                val cellH = (totalH - gap) * 0.5f
                for (row in 0..1) {
                    for (col in 0..1) {
                        val idx = row * 2 + col
                        val x = left + col * (cellW + gap)
                        val y = top + row * (cellH + gap)
                        drawSchematicCard(canvas, x, y, cellW, cellH, config.slotFor(idx), config, snapshot)
                        outHitBoxes?.add(SensorHitBox(RectF(x, y, x + cellW, y + cellH), SensorHitTarget.ValueSlot(idx)))
                    }
                }
            }

            ValuesGridLayout.GRID_2X3 -> {
                val cellW = (totalW - gap * 2f) / 3f
                val cellH = (totalH - gap) * 0.5f
                for (row in 0..1) {
                    for (col in 0..2) {
                        val idx = row * 3 + col
                        val x = left + col * (cellW + gap)
                        val y = top + row * (cellH + gap)
                        drawSchematicCard(canvas, x, y, cellW, cellH, config.slotFor(idx), config, snapshot)
                        outHitBoxes?.add(SensorHitBox(RectF(x, y, x + cellW, y + cellH), SensorHitTarget.ValueSlot(idx)))
                    }
                }
            }
        }
    }

    private fun drawSchematicCard(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        slot: GaugeSlotConfig,
        config: DashboardConfig,
        snapshot: TelemetrySnapshot
    ) {
        val pid = slot.pid
        val theme = config.themeFor(pid)
        val raw = snapshot.values[pid]
        val nowMs = System.currentTimeMillis()
        val isPaused = snapshot.isPidPaused(pid, nowMs)
        val isStale = snapshot.isPidStale(pid, config, nowMs)
        val frac = theme.progressFraction(raw)
        val accent = theme.resolveColor(raw, colorMuted)
        val isDanger = !isStale && theme.isDanger(raw)

        val radius = (min(w, h) * 0.12f).coerceIn(10f, 22f)
        rectF.set(x, y, x + w, y + h)
        fillPaint.color = colorSurface
        canvas.drawRoundRect(rectF, radius, radius, fillPaint)
        strokePaint.color = when {
            isDanger -> accent
            isPaused -> withAlpha(colorWarn, 140)
            else -> colorDivider
        }
        strokePaint.strokeWidth = if (isDanger) 3.5f else 2f
        canvas.drawRoundRect(rectF, radius, radius, strokePaint)

        val padX = (w * 0.08f).coerceAtLeast(10f)
        val headerSize = (h * 0.15f).coerceIn(12f, 26f)
        leftTextPaint.typeface = displayTypeface
        leftTextPaint.textSize = headerSize
        leftTextPaint.color = 0xFF9FB0C4.toInt()
        val label = if (isPaused) "${pid.shortLabel} · PAUSA" else if (isStale && raw != null) "${pid.shortLabel} · OLD" else pid.shortLabel
        canvas.drawText(label, x + padX, y + h * 0.23f, leftTextPaint)

        rightTextPaint.typeface = displayTypeface
        rightTextPaint.textSize = headerSize
        rightTextPaint.color = if (isStale) colorWarn else accent
        canvas.drawText(pid.unitFor(config.unitSystem), x + w - padX, y + h * 0.23f, rightTextPaint)

        textPaint.typeface = monoTypeface
        textPaint.textSize = min(h * 0.44f, w * 0.27f).coerceIn(24f, 118f)
        textPaint.color = when {
            raw == null -> colorMuted
            isStale -> withAlpha(Color.WHITE, 125)
            else -> Color.WHITE
        }
        canvas.drawText(pid.formatValue(raw, config.unitSystem), x + w * 0.5f, y + h * 0.67f, textPaint)

        val barTop = y + h * 0.82f
        val barH = (h * 0.068f).coerceIn(6f, 15f)
        val barW = w - padX * 2f
        rectF.set(x + padX, barTop, x + padX + barW, barTop + barH)
        fillPaint.color = 0xFF1D2633.toInt()
        canvas.drawRoundRect(rectF, barH * 0.5f, barH * 0.5f, fillPaint)
        if (frac > 0.01f) {
            rectF.set(x + padX, barTop, x + padX + barW * frac, barTop + barH)
            fillPaint.color = if (isStale) withAlpha(accent, 110) else accent
            canvas.drawRoundRect(rectF, barH * 0.5f, barH * 0.5f, fillPaint)
        }
    }

    private fun drawHighContrastGraph(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        config: DashboardConfig,
        snapshot: TelemetrySnapshot,
        connectionState: ConnectionState,
        outHitBoxes: MutableList<SensorHitBox>?
    ) {
        val totalW = right - left
        val legendW = (totalW * 0.255f).coerceIn(112f, 205f)
        val legendLeft = left
        val legendRight = left + legendW
        val plotLeft = legendRight + 14f
        val plotRight = right
        val plotW = (plotRight - plotLeft).coerceAtLeast(40f)
        val plotH = (bottom - top).coerceAtLeast(40f)

        rectF.set(plotLeft, top, plotRight, bottom)
        fillPaint.color = colorSurface
        canvas.drawRoundRect(rectF, 14f, 14f, fillPaint)
        strokePaint.color = colorDivider
        strokePaint.strokeWidth = 2f
        canvas.drawRoundRect(rectF, 14f, 14f, strokePaint)

        strokePaint.strokeWidth = 1.5f
        strokePaint.color = 0xFF1A2230.toInt()
        for (i in 1..3) {
            val y = top + plotH * (i / 4f)
            canvas.drawLine(plotLeft + 10f, y, plotRight - 10f, y, strokePaint)
        }

        val graphPids = config.activeGraphPids()
        val hasData = graphPids.any { (snapshot.history[it]?.size ?: 0) >= 2 }

        if (!hasData) {
            textPaint.typeface = displayTypeface
            textPaint.textSize = (plotH * 0.08f).coerceIn(14f, 22f)
            textPaint.color = colorMuted
            canvas.drawText("--", (plotLeft + plotRight) * 0.5f, (top + bottom) * 0.5f, textPaint)
        } else {
            val inset = 12f
            val innerW = (plotW - inset * 2f).coerceAtLeast(10f)
            val innerH = (plotH - inset * 2f).coerceAtLeast(10f)

            // Compute optional shared dynamic range per displayed unit (e.g., all 4 wheel speeds share one scale)
            data class DynamicRange(
                val minMetric: Float,
                val maxMetric: Float,
                val samplePid: ObdPid,
                val labelColor: Int
            )
            val dynamicRangesByUnit: Map<String, DynamicRange> = if (config.graphDynamicScale) {
                val activeWithSamples = graphPids.filter { (snapshot.history[it]?.size ?: 0) >= 2 }
                val grouped = activeWithSamples.groupBy { it.unitFor(config.unitSystem) }
                grouped.mapValues { (_, pidsInGroup) ->
                    var dataMin = Float.POSITIVE_INFINITY
                    var dataMax = Float.NEGATIVE_INFINITY
                    var allNonNegative = true
                    var minSpan = 0f
                    pidsInGroup.forEach { pid ->
                        val theme = config.themeFor(pid)
                        if (theme.minMetric < 0f) allNonNegative = false
                        minSpan = maxOf(minSpan, minimumDynamicSpanMetric(pid, theme.minMetric, theme.maxMetric))
                        snapshot.history[pid]?.forEach { v ->
                            if (v < dataMin) dataMin = v
                            if (v > dataMax) dataMax = v
                        }
                    }
                    if (!dataMin.isFinite() || !dataMax.isFinite()) {
                        val fallbackPid = pidsInGroup.first()
                        val fallbackTheme = config.themeFor(fallbackPid)
                        DynamicRange(fallbackTheme.minMetric, fallbackTheme.maxMetric, fallbackPid, fallbackTheme.graphColorArgb)
                    } else {
                        val rawSpan = (dataMax - dataMin).coerceAtLeast(0f)
                        val effMin: Float
                        val effMax: Float
                        if (rawSpan < minSpan) {
                            val center = (dataMin + dataMax) * 0.5f
                            var lo = center - minSpan * 0.5f
                            var hi = center + minSpan * 0.5f
                            if (allNonNegative && lo < 0f) {
                                lo = 0f
                                hi = minSpan
                            }
                            effMin = lo
                            effMax = hi
                        } else {
                            val pad = rawSpan * 0.20f
                            val lo = if (allNonNegative) (dataMin - pad).coerceAtLeast(0f) else dataMin - pad
                            val hi = dataMax + pad
                            effMin = lo
                            effMax = hi
                        }
                        val firstPid = pidsInGroup.first()
                        val lblColor = if (pidsInGroup.size == 1) {
                            withAlpha(config.themeFor(firstPid).graphColorArgb, 200)
                        } else {
                            0xCC9FB0C4.toInt()
                        }
                        DynamicRange(effMin, effMax, firstPid, lblColor)
                    }
                }
            } else {
                emptyMap()
            }

            graphPids.forEach { pid ->
                val samples = snapshot.history[pid] ?: return@forEach
                if (samples.size < 2) return@forEach
                val theme = config.themeFor(pid)
                val dyn = dynamicRangesByUnit[pid.unitFor(config.unitSystem)]
                val minV = dyn?.minMetric ?: theme.minMetric
                val maxV = dyn?.maxMetric ?: theme.maxMetric
                val span = (maxV - minV).coerceAtLeast(0.01f)
                val c = theme.graphColorArgb

                graphPath.reset()
                graphFillPath.reset()
                samples.forEachIndexed { sIdx, value ->
                    val x = plotLeft + inset + innerW * (sIdx / (samples.size - 1f).coerceAtLeast(1f))
                    val norm = ((value - minV) / span).coerceIn(0f, 1f)
                    val y = bottom - inset - innerH * norm
                    if (sIdx == 0) {
                        graphPath.moveTo(x, y)
                        graphFillPath.moveTo(x, bottom - inset)
                        graphFillPath.lineTo(x, y)
                    } else {
                        graphPath.lineTo(x, y)
                        graphFillPath.lineTo(x, y)
                    }
                }
                graphFillPath.lineTo(plotLeft + inset + innerW, bottom - inset)
                graphFillPath.close()

                fillPaint.shader = LinearGradient(
                    0f, top + inset, 0f, bottom - inset,
                    intArrayOf(withAlpha(c, 42), withAlpha(c, 0)),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(graphFillPath, fillPaint)
                fillPaint.shader = null

                strokePaint.strokeWidth = theme.lineStyle.strokeWidth
                strokePaint.color = c
                strokePaint.pathEffect = pathEffects[theme.lineStyle]
                canvas.drawPath(graphPath, strokePaint)
                strokePaint.pathEffect = null
            }

            // Keep dynamic axis min/max labels on the left side of the plot, clear of the top-right AA arrows
            if (config.graphDynamicScale && dynamicRangesByUnit.isNotEmpty()) {
                val rangeEntries = dynamicRangesByUnit.entries.take(2)
                val labelSize = (plotH * 0.048f).coerceIn(10f, 14f)
                leftTextPaint.typeface = monoTypeface
                leftTextPaint.textSize = labelSize
                rangeEntries.forEachIndexed { groupIdx, (unit, range) ->
                    val maxStr = "${formatAxisValue(range.samplePid, range.maxMetric, config.unitSystem)}${if (unit == "°C" || unit == "°F" || unit == "°") "°" else " $unit"}"
                    val minStr = formatAxisValue(range.samplePid, range.minMetric, config.unitSystem)
                    leftTextPaint.color = range.labelColor
                    if (groupIdx == 0) {
                        canvas.drawText(maxStr, plotLeft + 12f, top + labelSize + 7f, leftTextPaint)
                        canvas.drawText(minStr, plotLeft + 12f, bottom - 8f, leftTextPaint)
                    } else {
                        canvas.drawText(maxStr, plotLeft + 12f, top + labelSize * 2f + 12f, leftTextPaint)
                        canvas.drawText(minStr, plotLeft + 12f, bottom - labelSize - 13f, leftTextPaint)
                    }
                }
            }
        }

        val gap = if (graphPids.size >= 4) 8f else 10f
        val cardH = (plotH - gap * (graphPids.size - 1)) / graphPids.size.coerceAtLeast(1)
        val nowMs = System.currentTimeMillis()
        graphPids.forEachIndexed { idx, pid ->
            val cyTop = top + idx * (cardH + gap)
            val theme = config.themeFor(pid)
            val c = theme.graphColorArgb
            val raw = snapshot.values[pid]
            val stale = snapshot.isPidStale(pid, config, nowMs)
            rectF.set(legendLeft, cyTop, legendRight, cyTop + cardH)
            fillPaint.color = colorSurface
            canvas.drawRoundRect(rectF, 12f, 12f, fillPaint)
            fillPaint.color = if (stale) withAlpha(c, 120) else c
            canvas.drawRoundRect(legendLeft + 6f, cyTop + 8f, legendLeft + 12f, cyTop + cardH - 8f, 3f, 3f, fillPaint)

            // Mini sample line matching the trace's native DashPathEffect / thickness
            val sampleY = cyTop + cardH * 0.25f
            val sampleEnd = legendRight - 12f
            val sampleStart = (sampleEnd - 38f).coerceAtLeast(legendLeft + 68f)
            if (sampleEnd - sampleStart >= 18f) {
                strokePaint.color = c
                strokePaint.strokeWidth = if (theme.lineStyle == GraphLineStyle.THICK) 5.2f else 3.0f
                strokePaint.pathEffect = pathEffects[theme.lineStyle]
                canvas.drawLine(sampleStart, sampleY, sampleEnd, sampleY, strokePaint)
                strokePaint.pathEffect = null
            }

            leftTextPaint.typeface = displayTypeface
            leftTextPaint.textSize = (cardH * 0.23f).coerceIn(11f, 18f)
            leftTextPaint.color = c
            canvas.drawText(pid.shortLabel, legendLeft + 20f, cyTop + cardH * 0.34f, leftTextPaint)
            if (stale) {
                fillPaint.color = colorWarn
                canvas.drawCircle(legendRight - 12f, cyTop + cardH * 0.72f, 4f, fillPaint)
            }

            leftTextPaint.typeface = monoTypeface
            leftTextPaint.textSize = (cardH * 0.42f).coerceIn(18f, 36f)
            leftTextPaint.color = if (stale && raw != null) withAlpha(Color.WHITE, 125) else Color.WHITE
            canvas.drawText(pid.formatValue(raw, config.unitSystem), legendLeft + 20f, cyTop + cardH * 0.80f, leftTextPaint)

            // Only the value legend card is tappable — NOT the graph lines or plot area
            outHitBoxes?.add(SensorHitBox(RectF(legendLeft, cyTop, legendRight, cyTop + cardH), SensorHitTarget.GraphValue(idx)))
        }

        drawMinimalStatusMarker(canvas, right, top, snapshot, connectionState)
    }

    private fun drawMinimalStatusMarker(
        canvas: Canvas,
        right: Float,
        top: Float,
        snapshot: TelemetrySnapshot,
        @Suppress("UNUSED_PARAMETER") connectionState: ConnectionState
    ) {
        if (snapshot.isSimulationMode) {
            rightTextPaint.typeface = monoTypeface
            rightTextPaint.textSize = 14f
            rightTextPaint.color = colorWarn
            canvas.drawText("DEMO", right - 2f, top + 13f, rightTextPaint)
        }
    }

    private fun formatCompactTopViewValue(pid: ObdPid, raw: Float?, units: UnitSystem): String {
        val formatted = pid.formatValue(raw, units)
        val unit = pid.unitFor(units)
        return when (unit) {
            "°C", "°F", "°" -> if (raw != null) "$formatted°" else "--°"
            "V" -> if (raw != null) "${formatted}V" else "--.-V"
            "%" -> if (raw != null) "$formatted%" else "--%"
            else -> formatted
        }
    }

    private fun fitTextSize(text: String, preferredSize: Float, maxWidth: Float, minSize: Float): Float {
        textPaint.textSize = preferredSize
        val measured = textPaint.measureText(text)
        return if (measured <= maxWidth || measured <= 0f) {
            preferredSize
        } else {
            (preferredSize * (maxWidth / measured)).coerceAtLeast(minSize)
        }
    }

    private fun drawTopViewSensorWithIcon(
        canvas: Canvas,
        pid: ObdPid,
        valueStr: String,
        cx: Float,
        cy: Float,
        maxWidth: Float,
        preferredTextSize: Float,
        minTextSize: Float,
        color: Int,
        withShadow: Boolean
    ): RectF {
        leftTextPaint.typeface = monoTypeface
        val hasIcon = TopViewSensorIcons.hasIcon(pid)
        val iconRatio = 0.84f
        val gapRatio = 0.20f

        leftTextPaint.textSize = preferredTextSize
        val rawTextW = leftTextPaint.measureText(valueStr)
        val totalPrefW = if (hasIcon) {
            rawTextW + preferredTextSize * (iconRatio + gapRatio)
        } else {
            rawTextW
        }

        val textSize = if (totalPrefW <= maxWidth || totalPrefW <= 0f) {
            preferredTextSize
        } else {
            (preferredTextSize * (maxWidth / totalPrefW)).coerceAtLeast(minTextSize)
        }

        leftTextPaint.textSize = textSize
        val textW = leftTextPaint.measureText(valueStr)
        val iconSize = if (hasIcon) textSize * iconRatio else 0f
        val gap = if (hasIcon) textSize * gapRatio else 0f
        val groupW = iconSize + gap + textW
        val groupLeft = cx - groupW * 0.5f
        val baselineY = cy + textSize * 0.34f
        val iconTop = cy - iconSize * 0.50f
        val textLeft = groupLeft + iconSize + gap

        if (withShadow) {
            val shadowColor = 0xCC000000.toInt()
            val shadowOffset = (textSize * 0.055f).coerceIn(1.5f, 3.0f)
            if (hasIcon) {
                TopViewSensorIcons.draw(
                    canvas, pid, groupLeft, iconTop + shadowOffset, iconSize, shadowColor, fillPaint, strokePaint
                )
            }
            leftTextPaint.color = shadowColor
            canvas.drawText(valueStr, textLeft, baselineY + shadowOffset, leftTextPaint)
        }

        if (hasIcon) {
            TopViewSensorIcons.draw(
                canvas, pid, groupLeft, iconTop, iconSize, color, fillPaint, strokePaint
            )
        }
        leftTextPaint.color = color
        canvas.drawText(valueStr, textLeft, baselineY, leftTextPaint)

        return RectF(groupLeft, cy - textSize * 0.52f, groupLeft + groupW, cy + textSize * 0.52f)
    }

    private fun minimumDynamicSpanMetric(pid: ObdPid, minMetric: Float, maxMetric: Float): Float = when (pid) {
        ObdPid.VEHICLE_SPEED,
        ObdPid.WHEEL_SPD_FL, ObdPid.WHEEL_SPD_FR, ObdPid.WHEEL_SPD_RL, ObdPid.WHEEL_SPD_RR -> 5f
        ObdPid.OIL_TEMP, ObdPid.COOLANT, ObdPid.INTAKE_TEMP, ObdPid.CAT_TEMP,
        ObdPid.TPMS_FL_T, ObdPid.TPMS_FR_T, ObdPid.TPMS_RL_T, ObdPid.TPMS_RR_T -> 4f
        ObdPid.VOLTAGE -> 0.3f
        ObdPid.TPMS_FL_P, ObdPid.TPMS_FR_P, ObdPid.TPMS_RL_P, ObdPid.TPMS_RR_P -> 0.15f
        ObdPid.AFR_CMD -> 0.12f
        ObdPid.TIMING -> 4f
        ObdPid.ENGINE_LOAD, ObdPid.THROTTLE, ObdPid.PEDAL_POS, ObdPid.FUEL_LEVEL,
        ObdPid.STFT, ObdPid.LTFT -> 5f
        else -> ((maxMetric - minMetric) * 0.08f).coerceAtLeast(0.5f)
    }

    private fun formatAxisValue(pid: ObdPid, metricValue: Float, units: UnitSystem): String {
        val converted = pid.convertFromMetric(metricValue, units)
        return when {
            pid == ObdPid.VOLTAGE || pid == ObdPid.AFR_CMD -> String.format(java.util.Locale.US, "%.1f", converted)
            pid in ObdPid.TPMS_PRESSURE_PIDS -> if (units == UnitSystem.IMPERIAL) {
                String.format(java.util.Locale.US, "%.1f", converted)
            } else {
                String.format(java.util.Locale.US, "%.2f", converted)
            }
            kotlin.math.abs(converted) < 10f -> String.format(java.util.Locale.US, "%.1f", converted)
            else -> kotlin.math.round(converted).toInt().toString()
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
