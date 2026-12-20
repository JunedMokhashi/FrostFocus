package com.kingjinsight.frostfocus

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/** Light falling-snow backdrop. Stops drawing on its own when the screen is off. */
class SnowView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val count = 42
    private val x = FloatArray(count)
    private val y = FloatArray(count)
    private val r = FloatArray(count)
    private val speed = FloatArray(count)
    private val drift = FloatArray(count)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private var last = 0L
    private var ready = false

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val d = resources.displayMetrics.density
        for (i in 0 until count) {
            x[i] = Random.nextFloat() * w
            y[i] = Random.nextFloat() * h
            r[i] = (1f + Random.nextFloat() * 2.2f) * d
            speed[i] = (14f + Random.nextFloat() * 30f) * d   // px per second
            drift[i] = (Random.nextFloat() - 0.5f) * 12f * d
        }
        ready = true
    }

    override fun onDraw(canvas: Canvas) {
        if (!ready) return
        val now = System.nanoTime()
        val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
        last = now
        for (i in 0 until count) {
            y[i] += speed[i] * dt
            x[i] += drift[i] * dt
            if (y[i] > height + r[i]) { y[i] = -r[i]; x[i] = Random.nextFloat() * width }
            if (x[i] < -r[i]) x[i] = width + r[i] else if (x[i] > width + r[i]) x[i] = -r[i]
            paint.alpha = (90 + r[i] * 30f).toInt().coerceAtMost(210)
            canvas.drawCircle(x[i], y[i], r[i], paint)
        }
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        last = 0L
        super.onDetachedFromWindow()
    }
}
