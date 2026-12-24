// File: SpaceBackdrop.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/SpaceBackdrop.kt

package com.rtx.tv

import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import java.util.Random
import kotlin.math.*

/**
 * চলমান ডিজিটাল পৃথিবীর ব্যাকগ্রাউন্ড। কোনো ছবি ব্যবহার হয় না।
 * কম RAM-এর ফোনের জন্য সেকেন্ডে প্রায় ২০ ফ্রেম; স্ক্রিনে না থাকলে নিজে থেমে যায়।
 */
class SpaceBackdrop(private val d: Float) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()
    private val path = Path()
    private val tick = Runnable { invalidateSelf() }
    private var sky: Shader? = null
    private var halo: Shader? = null

    // গোলকের গায়ে সমানভাবে ছড়ানো বিন্দু (x, y, z)
    private val points = Array(240) { i ->
        val y = 1f - 2f * (i + 0.5f) / 240
        val r = sqrt(1f - y * y)
        val a = i * 2.39996f
        floatArrayOf(cos(a) * r, y, sin(a) * r)
    }
    private val nodes = points.filterIndexed { i, _ -> i % 6 == 0 }
    private val links = nodes.indices.flatMap { i ->
        (i + 1 until nodes.size).filter { j ->
            val a = nodes[i]
            val b = nodes[j]
            (a[0] - b[0]).pow(2) + (a[1] - b[1]).pow(2) + (a[2] - b[2]).pow(2) < 0.32f
        }.map { j -> i to j }
    }
    private val dust = Random(7).let { r -> Array(45) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.3f + r.nextFloat()) } }

    override fun onBoundsChange(bounds: Rect) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        sky = LinearGradient(0f, 0f, 0f, h,
            intArrayOf(0xFF050817.toInt(), 0xFF07123A.toInt(), 0xFF050817.toInt()),
            null, Shader.TileMode.CLAMP)
        halo = RadialGradient(w / 2, h * 0.23f, max(1f, w * 0.62f),
            intArrayOf(0x88006BFF.toInt(), 0x337B2FFF, 0), floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val time = (SystemClock.uptimeMillis() % 600_000L) / 1000f

        fill(0xFF050817.toInt())
        paint.shader = sky
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = halo
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        particles(canvas, w, h, time)
        globe(canvas, w / 2, h * 0.23f, w * 0.40f, time)
        towers(canvas, w, h, time)
        satellite(canvas, w * 0.13f, h * 0.14f + sin(time) * 5 * d)
        satellite(canvas, w * 0.87f, h * 0.12f + cos(time * 0.8f) * 5 * d)
        waves(canvas, w / 2, h * 0.23f - w * 0.40f, time)
        circuits(canvas, w, h, time)
        floor(canvas, w, h, time)

        scheduleSelf(tick, SystemClock.uptimeMillis() + 50)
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

    private fun particles(canvas: Canvas, w: Float, h: Float, time: Float) {
        fill(0x8800E5FF.toInt())
        for (p in dust) {
            val y = (p[1] - time * 0.008f * p[2]).mod(1f)
            canvas.drawCircle(p[0] * w, y * h, p[2] * 1.2f * d, paint)
        }
    }

    private fun globe(canvas: Canvas, cx: Float, cy: Float, r: Float, time: Float) {
        line(0x9900E5FF.toInt(), 1.4f)
        canvas.drawCircle(cx, cy, r, paint)
        val spin = time * 0.22f

        line(0x33006BFF, 1f)
        for (i in 0 until 6) {
            val half = abs(cos(spin + i * PI.toFloat() / 6)) * r
            oval.set(cx - half, cy - r, cx + half, cy + r)
            canvas.drawOval(oval, paint)
        }
        for (k in -2..2) {
            val y = cy + r * k / 3f
            val half = sqrt(1f - (k / 3f).pow(2)) * r
            oval.set(cx - half, y - half * 0.12f, cx + half, y + half * 0.12f)
            canvas.drawOval(oval, paint)
        }

        val c = cos(spin)
        val s = sin(spin)
        fun x(p: FloatArray) = cx + (p[0] * c + p[2] * s) * r
        fun depth(p: FloatArray) = p[2] * c - p[0] * s
        fill(0xAA00BFFF.toInt())
        for (p in points) if (depth(p) > 0) canvas.drawCircle(x(p), cy + p[1] * r, (0.6f + depth(p)) * d, paint)

        line(0x8800E5FF.toInt(), 0.8f)
        links.forEachIndexed { n, (i, j) ->
            val a = nodes[i]
            val b = nodes[j]
            if (depth(a) <= 0 || depth(b) <= 0) return@forEachIndexed
            canvas.drawLine(x(a), cy + a[1] * r, x(b), cy + b[1] * r, paint)
            if (n % 5 == 0) {
                // লাইনের ওপর চলমান ডেটা
                val t = (time * 0.6f + n * 0.13f).mod(1f)
                fill(0xFFFFFFFF.toInt())
                canvas.drawCircle(x(a) + (x(b) - x(a)) * t, cy + (a[1] + (b[1] - a[1]) * t) * r, 1.8f * d, paint)
                line(0x8800E5FF.toInt(), 0.8f)
            }
        }
    }

    private fun towers(canvas: Canvas, w: Float, h: Float, time: Float) {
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
            var row = 0
            while (y < base - 4 * d) {
                if ((row + i + time.toInt()) % 3 != 0) canvas.drawRect(left + 3 * d, y, left + width - 3 * d, y + 1.6f * d, paint)
                y += 8 * d
                row++
            }
            if (i == 0) {
                line(0xAA00E5FF.toInt(), 1f)
                canvas.drawLine(left + width / 2, top, left + width / 2, top - 30 * d, paint)
                fill(if (time.mod(1.4f) < 0.7f) 0xFFFF3B5C.toInt() else 0x55FF3B5C)
                canvas.drawCircle(left + width / 2, top - 30 * d, 3 * d, paint)
            }
        }
    }

    private fun satellite(canvas: Canvas, x: Float, y: Float) {
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.rotate(-22f)
        fill(0xCC006BFF.toInt())
        canvas.drawRect(-22 * d, -5 * d, -7 * d, 5 * d, paint)
        canvas.drawRect(7 * d, -5 * d, 22 * d, 5 * d, paint)
        fill(0xFFB8D8FF.toInt())
        canvas.drawRect(-5 * d, -7 * d, 5 * d, 7 * d, paint)
        line(0xFFB8D8FF.toInt(), 1f)
        canvas.drawLine(-22 * d, 0f, 22 * d, 0f, paint)
        canvas.restoreToCount(save)
    }

    private fun waves(canvas: Canvas, cx: Float, cy: Float, time: Float) {
        for (i in 0..2) {
            val t = (time * 0.6f + i / 3f).mod(1f)
            val r = (8 + 26 * t) * d
            line(Color.argb((220 * (1 - t)).toInt(), 0, 229, 255), 2.4f)
            oval.set(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(oval, 225f, 90f, false, paint)
        }
    }

    private fun circuits(canvas: Canvas, w: Float, h: Float, time: Float) {
        for (i in 0 until 6) {
            val left = i % 2 == 0
            val y = h * (0.55f + 0.06f * i)
            val from = if (left) 0f else w
            val dir = if (left) 1f else -1f
            path.reset()
            path.moveTo(from, y)
            path.lineTo(from + dir * 20 * d, y)
            path.lineTo(from + dir * 34 * d, y + 14 * d)
            path.lineTo(from + dir * 52 * d, y + 14 * d)
            line(if (left) 0x6600E5FF else 0x667B2FFF, 1f)
            canvas.drawPath(path, paint)
            val t = (time * 0.5f + i * 0.21f).mod(1f)
            fill(0xFF00E5FF.toInt())
            canvas.drawCircle(from + dir * 52 * d * t, y + 14 * d * ((t - 0.38f) / 0.27f).coerceIn(0f, 1f), 2 * d, paint)
        }
    }

    private fun floor(canvas: Canvas, w: Float, h: Float, time: Float) {
        val horizon = h * 0.86f
        line(0x33006BFF, 1f)
        for (i in -6..6) canvas.drawLine(w / 2 + i * w * 0.03f, horizon, w / 2 + i * w * 0.2f, h, paint)
        for (i in 0 until 7) {
            val t = (i / 7f + time * 0.05f).mod(1f)
            val y = horizon + (h - horizon) * t * t
            canvas.drawLine(0f, y, w, y, paint)
        }
        for (i in 1..3) {
            line(if (i == 2) 0x887B2FFF.toInt() else 0x8800E5FF.toInt(), 1.2f)
            val half = w * 0.13f * i
            oval.set(w / 2 - half, h - 9 * d * i - 6 * d, w / 2 + half, h + 9 * d * i - 6 * d)
            canvas.drawOval(oval, paint)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
