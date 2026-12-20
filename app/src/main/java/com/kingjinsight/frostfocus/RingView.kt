package com.kingjinsight.frostfocus

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View

/** Frosty countdown ring: the arc shrinks as time runs out, mm:ss in the middle. */
class RingView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val stroke = 14f * density
    private val rect = RectF()

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = Color.argb(45, 255, 255, 255)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    private val timeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2FAFF")
        textAlign = Paint.Align.CENTER
        textSize = 64f * resources.displayMetrics.scaledDensity
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9FC4E6")
        textAlign = Paint.Align.CENTER
        textSize = 15f * resources.displayMetrics.scaledDensity
        letterSpacing = 0.15f
    }

    private var fraction = 1f
    private var timeString = "25:00"
    private var labelString = "FOCUS"

    fun update(leftMs: Long, totalMs: Long, modeName: String) {
        val f = if (totalMs > 0) leftMs.toFloat() / totalMs else 0f
        // Round up so 00:00 only shows when time is really over.
        val secs = (leftMs + 999) / 1000
        val t = "%02d:%02d".format(secs / 60, secs % 60)
        val l = modeName.uppercase()
        if (f != fraction || t != timeString || l != labelString) {
            fraction = f.coerceIn(0f, 1f)
            timeString = t
            labelString = l
            invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val pad = stroke / 2 + 2 * density
        rect.set(pad, pad, w - pad, h - pad)
        arc.shader = SweepGradient(
            w / 2f, h / 2f,
            intArrayOf(Color.parseColor("#6FB1FF"), Color.parseColor("#D8F1FF"), Color.parseColor("#6FB1FF")),
            null
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawArc(rect, 0f, 360f, false, track)
        if (fraction > 0f) {
            canvas.save()
            canvas.rotate(-90f, width / 2f, height / 2f)
            canvas.drawArc(rect, 0f, 360f * fraction, false, arc)
            canvas.restore()
        }
        val cy = height / 2f
        canvas.drawText(timeString, width / 2f, cy + timeText.textSize * 0.18f, timeText)
        canvas.drawText(labelString, width / 2f, cy - timeText.textSize * 0.55f, label)
    }
}
