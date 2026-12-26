package com.example.car

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.data.ObdPid

/**
 * Crisp 24x24 vector icons rendered directly on Android Canvas for TOP_VIEW non-wheel sensors.
 * Currently covers the trial set requested for MX-5 ND2: Battery, Intake Air (IAT), and Oil.
 */
object TopViewSensorIcons {

    fun hasIcon(pid: ObdPid): Boolean = when (pid) {
        ObdPid.VOLTAGE,
        ObdPid.INTAKE_TEMP,
        ObdPid.OIL_TEMP -> true
        else -> false
    }

    fun draw(
        canvas: Canvas,
        pid: ObdPid,
        left: Float,
        top: Float,
        size: Float,
        color: Int,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        if (size <= 0f || !hasIcon(pid)) return

        val savedStrokeStyle = strokePaint.style
        val savedStrokeCap = strokePaint.strokeCap
        val savedStrokeJoin = strokePaint.strokeJoin
        val savedStrokeWidth = strokePaint.strokeWidth
        val savedPathEffect = strokePaint.pathEffect

        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.strokeJoin = Paint.Join.ROUND
        strokePaint.pathEffect = null
        strokePaint.color = color
        fillPaint.color = color
        fillPaint.shader = null

        canvas.save()
        canvas.translate(left, top)
        val s = size / 24f
        canvas.scale(s, s)

        when (pid) {
            ObdPid.OIL_TEMP -> drawOilCan(canvas, fillPaint, strokePaint)
            ObdPid.VOLTAGE -> drawBattery(canvas, fillPaint, strokePaint)
            ObdPid.INTAKE_TEMP -> drawIntakeAirTemp(canvas, fillPaint, strokePaint)
            else -> Unit
        }

        canvas.restore()

        strokePaint.style = savedStrokeStyle
        strokePaint.strokeCap = savedStrokeCap
        strokePaint.strokeJoin = savedStrokeJoin
        strokePaint.strokeWidth = savedStrokeWidth
        strokePaint.pathEffect = savedPathEffect
    }

    /** Classic automotive oil can with spout and oil droplet. */
    private fun drawOilCan(canvas: Canvas, fillPaint: Paint, strokePaint: Paint) {
        strokePaint.strokeWidth = 2.0f

        val body = Path().apply {
            // Left handle loop
            moveTo(4.2f, 12.2f)
            lineTo(1.6f, 10.6f)
            lineTo(2.6f, 8.2f)
            lineTo(5.8f, 10.0f)
            // Body top + spout extending right
            lineTo(13.2f, 10.0f)
            lineTo(15.2f, 12.2f)
            lineTo(21.2f, 9.8f)
            lineTo(21.2f, 11.4f)
            lineTo(14.8f, 17.6f)
            lineTo(4.2f, 17.6f)
            close()
        }
        canvas.drawPath(body, strokePaint)

        // Cap stem and bar
        canvas.drawLine(9.5f, 10.0f, 9.5f, 7.2f, strokePaint)
        canvas.drawLine(7.0f, 7.2f, 12.0f, 7.2f, strokePaint)

        // Oil drop at spout tip
        val drop = Path().apply {
            moveTo(21.6f, 13.6f)
            cubicTo(20.2f, 15.6f, 20.0f, 16.5f, 20.0f, 17.1f)
            cubicTo(20.0f, 18.1f, 20.7f, 18.9f, 21.6f, 18.9f)
            cubicTo(22.5f, 18.9f, 23.2f, 18.1f, 23.2f, 17.1f)
            cubicTo(23.2f, 16.5f, 23.0f, 15.6f, 21.6f, 13.6f)
            close()
        }
        canvas.drawPath(drop, fillPaint)
    }

    /** Classic automotive 12V battery icon with top terminals and - / + marks. */
    private fun drawBattery(canvas: Canvas, fillPaint: Paint, strokePaint: Paint) {
        strokePaint.strokeWidth = 2.0f

        val body = RectF(2.2f, 7.4f, 21.8f, 19.2f)
        canvas.drawRoundRect(body, 2.0f, 2.0f, strokePaint)

        // Terminals
        canvas.drawRoundRect(RectF(5.5f, 4.4f, 9.0f, 7.4f), 0.7f, 0.7f, fillPaint)
        canvas.drawRoundRect(RectF(15.0f, 4.4f, 18.5f, 7.4f), 0.7f, 0.7f, fillPaint)

        // Minus (-)
        strokePaint.strokeWidth = 1.9f
        canvas.drawLine(5.8f, 13.3f, 9.6f, 13.3f, strokePaint)

        // Plus (+)
        canvas.drawLine(14.4f, 13.3f, 18.2f, 13.3f, strokePaint)
        canvas.drawLine(16.3f, 11.4f, 16.3f, 15.2f, strokePaint)
    }

    /** Airflow waves paired with a compact thermometer for Intake Air Temperature (IAT). */
    private fun drawIntakeAirTemp(canvas: Canvas, fillPaint: Paint, strokePaint: Paint) {
        strokePaint.strokeWidth = 1.9f

        // 3 horizontal airflow waves entering from the left
        val topWave = Path().apply {
            moveTo(2.0f, 8.8f)
            quadTo(5.2f, 7.0f, 8.2f, 8.8f)
            quadTo(10.8f, 10.2f, 13.2f, 8.8f)
        }
        val midWave = Path().apply {
            moveTo(3.0f, 12.6f)
            quadTo(6.2f, 10.9f, 9.2f, 12.6f)
            quadTo(11.4f, 13.8f, 13.6f, 12.6f)
        }
        val botWave = Path().apply {
            moveTo(2.0f, 16.4f)
            quadTo(5.2f, 14.8f, 8.2f, 16.4f)
            quadTo(10.4f, 17.6f, 12.6f, 16.4f)
        }
        canvas.drawPath(topWave, strokePaint)
        canvas.drawPath(midWave, strokePaint)
        canvas.drawPath(botWave, strokePaint)

        // Thermometer stem and bulb on the right
        strokePaint.strokeWidth = 1.9f
        canvas.drawLine(18.6f, 5.2f, 18.6f, 14.8f, strokePaint)
        canvas.drawCircle(18.6f, 17.3f, 2.7f, fillPaint)
    }
}
