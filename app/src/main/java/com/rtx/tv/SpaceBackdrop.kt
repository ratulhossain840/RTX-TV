// File: SpaceBackdrop.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/SpaceBackdrop.kt

package com.rtx.tv

import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import java.util.Random
import kotlin.math.*

/**
 * ডিজিটাল পৃথিবীর ব্যাকগ্রাউন্ড, কম RAM-এর ফোনের জন্য হালকা।
 * স্থির অংশ একবারই ছোট bitmap-এ আঁকা হয়; শুধু বিন্দু, স্যাটেলাইট আর তরঙ্গ নড়ে।
 * আঙুল ছোঁয়ালে অ্যানিমেশন থেমে থাকে, যাতে বাটন দ্রুত সাড়া দেয়।
 */
class SpaceBackdrop(private val d: Float) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val oval = RectF()
    private val tick = Runnable { invalidateSelf() }
    private var still: Bitmap? = null
    private var calmUntil = 0L
    private var time = 0f
    private var lastFrame = 0L

    private val points = Array(120) { i ->
        val y = 1f - 2f * (i + 0.5f) / 120
        val r = sqrt(1f - y * y)
        val a = i * 2.39996f
        floatArrayOf(cos(a) * r, y, sin(a) * r)
    }
    private val dots = FloatArray(points.size * 2)
    private val dust = Random(7).let { r ->
        Array(18) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.3f + r.nextFloat()) }
    }

    /** স্পর্শ করলে কিছুক্ষণ অ্যানিমেশন বন্ধ। */
    fun rest() {
        calmUntil = SystemClock.uptimeMillis() + 1200
    }

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.width() < 2 || bounds.height() < 2) return
        val w = bounds.width() / 2
        val h = bounds.height() / 2
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(0.5f, 0.5f)
        drawStill(canvas, bounds.width().toFloat(), bounds.height().toFloat())
        still = bitmap
    }

    override fun draw(canvas: Canvas) {
        val image = still ?: return
        val now = SystemClock.uptimeMillis()
        val resting = now < calmUntil
        if (!resting && lastFrame != 0L) time += min(now - lastFrame, 100L) / 1000f
        lastFrame = now

        canvas.drawBitmap(image, null, bounds, smooth)
        drawMoving(canvas, bounds.width().toFloat(), bounds.height().toFloat())

        unscheduleSelf(tick)
        scheduleSelf(tick, if (resting) calmUntil else now + 80)
    }

    private fun drawStill(canvas: Canvas, w: Float, h: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, 0f, 0f, h,
            intArrayOf(0xFF050817.toInt(), 0xFF07123A.toInt(), 0xFF050817.toInt()),
            null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = RadialGradient(w / 2, h * 0.23f, w * 0.62f,
            intArrayOf(0x88006BFF.toInt(), 0x337B2FFF, 0), floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // পৃথিবীর রেখা
        val cx = w / 2
        val cy = h * 0.23f
        val r = w * 0.40f
        line(0x9900E5FF.toInt(), 1.4f)
        canvas.drawCircle(cx, cy, r, paint)
        line(0x33006BFF, 1f)
        for (i in 1..3) {
            oval.set(cx - r * i / 4f, cy - r, cx + r * i / 4f, cy + r)
            canvas.drawOval(oval, paint)
        }
        for (k in -2..2) {
            val y = cy + r * k / 3f
            val half = sqrt(1f - (k / 3f).pow(2)) * r
            oval.set(cx - half, y - half * 0.12f, cx + half, y + half * 0.12f)
            canvas.drawOval(oval, paint)
        }

        // সার্ভার টাওয়ার
        val base = h * 0.52f
        val heights = floatArrayOf(0.17f, 0.11f, 0.08f)
        for (side in 0..1) for ((i, tall) in heights.withIndex()) {
            val width = w * 0.055f
            val left = if (side == 0) i * width * 1.15f else w - (i + 1) * width * 1.15f
            val top = base - h * tall
            fill(0xCC0A1240.toInt())
            canvas.drawRect(left, top, left + width, base, paint)
            line(0x66006BFF, 1f)
            canvas.drawRect(left, top, left + width, base, paint)
            fill(if (side == 0) 0x9900E5FF.toInt() else 0x997B2FFF.toInt())
            var y = top + 6 * d
            while (y < base - 4 * d) {
                canvas.drawRect(left + 3 * d, y, left + width - 3 * d, y + 1.6f * d, paint)
                y += 9 * d
            }
        }

        // নিচের গ্রিড আর আলোর বৃত্ত
        val horizon = h * 0.86f
        line(0x33006BFF, 1f)
        for (i in -6..6) canvas.drawLine(w / 2 + i * w * 0.03f, horizon, w / 2 + i * w * 0.2f, h, paint)
        for (i in 1..6) {
            val t = i / 6f
            canvas.drawLine(0f, horizon + (h - horizon) * t * t, w, horizon + (h - horizon) * t * t, paint)
        }
        line(0x8800E5FF.toInt(), 1.2f)
        for (i in 1..3) {
            val half = w * 0.13f * i
            oval.set(w / 2 - half, h - 9 * d * i - 6 * d, w / 2 + half, h + 9 * d * i - 6 * d)
            canvas.drawOval(oval, paint)
        }
    }

    private fun drawMoving(canvas: Canvas, w: Float, h: Float) {
        fill(0x8800E5FF.toInt())
        for (p in dust) {
            val y = (p[1] - time * 0.01f * p[2]).mod(1f)
            canvas.drawCircle(p[0] * w, y * h, p[2] * 1.3f * d, paint)
        }

        val cx = w / 2
        val cy = h * 0.23f
        val r = w * 0.40f
        val c = cos(time * 0.25f)
        val s = sin(time * 0.25f)
        var n = 0
        for (p in points) {
            if (p[2] * c - p[0] * s <= 0) continue
            dots[n++] = cx + (p[0] * c + p[2] * s) * r
            dots[n++] = cy + p[1] * r
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 2.6f * d
        paint.color = 0xCC00BFFF.toInt()
        canvas.drawPoints(dots, 0, n, paint)
        line(0x5500E5FF, 0.8f)
        var i = 0
        while (i + 16 < n) {
            canvas.drawLine(dots[i], dots[i + 1], dots[i + 16], dots[i + 17], paint)
            i += 10
        }

        satellite(canvas, w * 0.13f, h * 0.14f + sin(time) * 5 * d)
        satellite(canvas, w * 0.87f, h * 0.12f + cos(time * 0.8f) * 5 * d)

        for (k in 0..1) {
            val t = (time * 0.6f + k / 2f).mod(1f)
            val radius = (8 + 26 * t) * d
            line(Color.argb((220 * (1 - t)).toInt(), 0, 229, 255), 2.4f)
            oval.set(cx - radius, cy - r - radius, cx + radius, cy - r + radius)
            canvas.drawArc(oval, 225f, 90f, false, paint)
        }
    }

    private fun satellite(canvas: Canvas, x: Float, y: Float) {
        fill(0xCC006BFF.toInt())
        canvas.drawRect(x - 22 * d, y - 5 * d, x - 7 * d, y + 5 * d, paint)
        canvas.drawRect(x + 7 * d, y - 5 * d, x + 22 * d, y + 5 * d, paint)
        fill(0xFFB8D8FF.toInt())
        canvas.drawRect(x - 5 * d, y - 7 * d, x + 5 * d, y + 7 * d, paint)
    }

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun line(color: Int, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width * d
        paint.color = color
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
