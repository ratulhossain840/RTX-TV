// File: Neon.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/Neon.kt

package com.rtx.tv

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.Drawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ReplacementSpan
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.PathParser

/** নিয়ন থিম: ব্যাকগ্রাউন্ড, 3D গ্লাস বাটন আর আইকন। */
object Neon {
    private const val CYAN = 0xFF00E5FF.toInt()
    private const val PURPLE = 0xFF7B2FFF.toInt()
    private const val BLUE = 0xFF006BFF.toInt()
    private const val WHITE = Color.WHITE

    private const val POWER = "M13,3h-2v10h2V3zM17.83,5.17l-1.42,1.42C17.99,7.86 19,9.81 19,12c0,3.87 -3.13,7 -7,7s-7,-3.13 -7,-7c0,-2.19 1.01,-4.14 2.58,-5.42L6.17,5.17C4.23,6.82 3,9.26 3,12c0,4.97 4.03,9 9,9s9,-4.03 9,-9c0,-2.74 -1.23,-5.18 -3.17,-6.83z"
    private const val MIC = "M12,14c1.66,0 3,-1.34 3,-3V5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z"
    private const val CAST = "M21,3H3c-1.1,0 -2,0.9 -2,2v3h2V5h18v14h-7v2h7c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM1,18v3h3c0,-1.66 -1.34,-3 -3,-3zM1,14v2c2.76,0 5,2.24 5,5h2c0,-3.87 -3.13,-7 -7,-7zM1,10v2c4.97,0 9,4.03 9,9h2c0,-6.08 -4.93,-11 -11,-11z"
    private const val BACK = "M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88c3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z"
    private const val HOME = "M10,20v-6h4v6h5v-8h3L12,3L2,12h3v8z"
    private const val MENU = "M3,18h18v-2H3v2zM3,13h18v-2H3v2zM3,6v2h18V6H3z"
    private const val VOLUME = "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02z"
    private const val MUTE = "M3,9v6h4l5,5V4L7,9H3zM15,8.4L16.4,7L18.5,9.1L20.6,7L22,8.4L19.9,10.5L22,12.6L20.6,14L18.5,11.9L16.4,14L15,12.6L17.1,10.5z"
    private const val TV = "M21,3H3c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h5v2h8v-2h5c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM21,17H3V5h18v12z"
    private const val SEARCH = "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5C16,5.91 13.09,3 9.5,3S3,5.91 3,9.5S5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5S14,7.01 14,9.5S11.99,14 9.5,14z"
    private const val REWIND = "M11,18V6l-8.5,6zM11.5,12l8.5,6V6z"
    private const val FORWARD = "M4,18l8.5,-6L4,6v12zM13,6v12l8.5,-6z"
    private const val PLAY = "M3,5v14l10,-7zM15,5h2.5v14H15zM19.5,5H22v14h-2.5z"
    private const val KEYBOARD = "M4,5h16c1.1,0 2,0.9 2,2v10c0,1.1 -0.9,2 -2,2H4c-1.1,0 -2,-0.9 -2,-2V7c0,-1.1 0.9,-2 2,-2zM5,8v2h2V8zM9,8v2h2V8zM13,8v2h2V8zM17,8v2h2V8zM5,11v2h2v-2zM9,11v2h2v-2zM13,11v2h2v-2zM17,11v2h2v-2zM8,15v2h8v-2z"
    private const val YOUTUBE = "M21.6,7.2c-0.2,-0.9 -0.9,-1.6 -1.8,-1.8C18.2,5 12,5 12,5s-6.2,0 -7.8,0.4c-0.9,0.2 -1.6,0.9 -1.8,1.8C2,8.8 2,12 2,12s0,3.2 0.4,4.8c0.2,0.9 0.9,1.6 1.8,1.8C5.8,19 12,19 12,19s6.2,0 7.8,-0.4c0.9,-0.2 1.6,-0.9 1.8,-1.8C22,15.2 22,12 22,12s0,-3.2 -0.4,-4.8zM10,15V9l5.2,3z"
    private const val CROWN = "M5,16L3,5l5.5,5L12,4l3.5,6L21,5l-2,11zM5,18h14v2H5z"
    private const val ROCKET = "M12,2c3,2 4.5,5 4.5,9l-1.5,5h-6l-1.5,-5c0,-4 1.5,-7 4.5,-9zM12,7.5a2,2 0 1,0 0.1,0zM7,12l-3,4v3l4,-3zM17,12l3,4v3l-4,-3zM10,17h4l-2,5z"
    private const val GEAR = "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94s-0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6s-1.62,3.6 -3.6,3.6z"

    fun apply(activity: Activity) {
        val d = activity.resources.displayMetrics.density
        activity.findViewById<android.view.View>(R.id.rootRemote).background = SpaceBackdrop(d)

        fun button(id: Int, icon: String?, label: String, a: Int = CYAN, b: Int = BLUE,
                   tint: Int = WHITE, fill: Int = 0xD90A1550.toInt()) {
            val view = activity.findViewById<TextView>(id)
            view.background = GlassButton(d, a, b, fill)
            view.setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt())
            if (icon == null) {
                view.text = label
                return
            }
            val size = (if (label.isEmpty()) 30 else 20) * d
            val text = SpannableString(if (label.isEmpty()) "i" else "i $label")
            text.setSpan(IconSpan(icon, size.toInt(), tint), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            view.text = text
        }

        button(R.id.btnPower, POWER, "পাওয়ার", PURPLE, PURPLE, 0xFFFF5A7A.toInt())
        button(R.id.btnVoice, MIC, "", CYAN, CYAN, WHITE, 0xFF0A3A8C.toInt())
        button(R.id.btnCast, CAST, "কাস্ট", CYAN, PURPLE)
        button(R.id.btnUp, null, "▲")
        button(R.id.btnLeft, null, "◀", PURPLE, BLUE)
        button(R.id.btnRight, null, "▶", BLUE, CYAN)
        button(R.id.btnDown, null, "▼")
        button(R.id.btnOk, null, "OK", CYAN, PURPLE, WHITE, 0xFF3A13A8.toInt())
        button(R.id.btnBack, BACK, "ব্যাক", CYAN, PURPLE)
        button(R.id.btnHome, HOME, "হোম")
        button(R.id.btnMenu, MENU, "মেনু", BLUE, PURPLE)
        button(R.id.btnVolUp, VOLUME, "ভলিউম +", PURPLE, BLUE)
        button(R.id.btnVolDown, VOLUME, "ভলিউম −", PURPLE, BLUE)
        button(R.id.btnMute, MUTE, "", CYAN, BLUE, 0xFFFF4D5E.toInt())
        button(R.id.btnSearch, SEARCH, "")
        button(R.id.btnChUp, TV, "চ্যানেল +", BLUE, PURPLE)
        button(R.id.btnChDown, TV, "চ্যানেল −", BLUE, PURPLE)
        button(R.id.btnRewind, REWIND, "", PURPLE, BLUE, 0xFFFFB300.toInt())
        button(R.id.btnPlay, PLAY, "")
        button(R.id.btnForward, FORWARD, "", BLUE, PURPLE, 0xFFFFB300.toInt())
        button(R.id.btnSend, KEYBOARD, "টিভিতে লিখুন", CYAN, BLUE)
        button(R.id.btnYoutube, YOUTUBE, "YouTube সার্চ", BLUE, PURPLE, 0xFFFF2B2B.toInt())

        val field = activity.findViewById<TextView>(R.id.editText)
        field.background = GlassButton(d, PURPLE, CYAN, 0xE60A1550.toInt(), true)
        val hint = SpannableString("i  এখানে লিখুন…")
        hint.setSpan(IconSpan(ROCKET, (24 * d).toInt(), WHITE), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        field.hint = hint
        field.setHintTextColor(CYAN)

        val crown = activity.findViewById<ImageView>(R.id.imgCrown)
        crown.background = GlassButton(d, CYAN, BLUE, 0xD90A1550.toInt())
        crown.setImageDrawable(Icon(CROWN, 0xFFFFC233.toInt()))
        val gear = activity.findViewById<ImageView>(R.id.btnSettings)
        gear.background = GlassButton(d, CYAN, BLUE, 0xD90A1550.toInt())
        gear.setImageDrawable(Icon(GEAR, WHITE))

        activity.findViewById<TextView>(R.id.txtTitle).apply {
            val title = SpannableString("RTX\nCONTROL")
            title.setSpan(android.text.style.ForegroundColorSpan(CYAN), 4, title.length, 0)
            title.setSpan(android.text.style.RelativeSizeSpan(0.65f), 4, title.length, 0)
            text = title
            typeface = Typeface.create("sans-serif-black", Typeface.ITALIC)
            setShadowLayer(24f, 0f, 0f, BLUE)
        }
    }

    private fun iconPath(data: String): Path =
        PathParser.createPathFromPathData(data)!!.apply { fillType = Path.FillType.EVEN_ODD }

    private abstract class Base : Drawable() {
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(filter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class Icon(data: String, color: Int) : Base() {
        private val path = iconPath(data)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        override fun getIntrinsicWidth() = 96
        override fun getIntrinsicHeight() = 96
        override fun draw(canvas: Canvas) {
            val save = canvas.save()
            canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
            canvas.scale(bounds.width() / 24f, bounds.height() / 24f)
            canvas.drawPath(path, paint)
            canvas.restoreToCount(save)
        }
    }

    /** লেখার পাশে মাঝ বরাবর আইকন। */
    private class IconSpan(data: String, private val size: Int, color: Int) : ReplacementSpan() {
        private val icon = Icon(data, color).apply { setBounds(0, 0, size, size) }
        override fun getSize(p: Paint, text: CharSequence?, start: Int, end: Int,
                             fm: Paint.FontMetricsInt?): Int {
            if (fm != null) {
                val f = p.fontMetricsInt
                val middle = (f.ascent + f.descent) / 2
                fm.ascent = minOf(f.ascent, middle - size / 2)
                fm.top = fm.ascent
                fm.descent = maxOf(f.descent, middle + size / 2)
                fm.bottom = fm.descent
            }
            return size
        }

        override fun draw(c: Canvas, text: CharSequence?, start: Int, end: Int, x: Float,
                          top: Int, y: Int, bottom: Int, p: Paint) {
            val f = p.fontMetricsInt
            val save = c.save()
            c.translate(x, y + (f.ascent + f.descent) / 2f - size / 2f)
            icon.draw(c)
            c.restoreToCount(save)
        }
    }

    private class GlassButton(private val d: Float, private val a: Int, private val b: Int,
                              private val fill: Int,
                              private val arrows: Boolean = false) : Base() {
        private val shape = Path()

        private fun outline(r: RectF, cut: Float) {
            shape.reset()
            shape.moveTo(r.left + cut, r.top)
            shape.lineTo(r.right - cut, r.top)
            shape.quadTo(r.right, r.top, r.right, r.top + cut)
            shape.lineTo(r.right, r.bottom - cut)
            shape.quadTo(r.right, r.bottom, r.right - cut, r.bottom)
            shape.lineTo(r.left + cut, r.bottom)
            shape.quadTo(r.left, r.bottom, r.left, r.bottom - cut)
            shape.lineTo(r.left, r.top + cut)
            shape.quadTo(r.left, r.top, r.left + cut, r.top)
            shape.close()
        }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var pressed = false

        override fun isStateful() = true
        override fun onStateChange(state: IntArray): Boolean {
            val now = android.R.attr.state_pressed in state
            if (now == pressed) return false
            pressed = now
            invalidateSelf()
            return true
        }

        override fun draw(canvas: Canvas) {
            val r = RectF(bounds).apply { inset(4 * d, 4 * d) }
            val radius = 18 * d
            outline(r, 14 * d)
            val edge = LinearGradient(r.left, r.top, r.right, r.bottom, a, b, Shader.TileMode.CLAMP)

            // বাইরের নিয়ন আভা
            paint.style = Paint.Style.STROKE
            paint.shader = edge
            for (i in 3 downTo 1) {
                paint.strokeWidth = i * (if (pressed) 3.4f else 2.4f) * d
                paint.alpha = if (pressed) 80 else 40
                canvas.drawPath(shape, paint)
            }
            // বাটনের গা
            paint.style = Paint.Style.FILL
            paint.alpha = 255
            val top = if (pressed) a else fill
            paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, top, 0xFF050A2A.toInt(),
                Shader.TileMode.CLAMP)
            canvas.drawPath(shape, paint)
            // কাঁচের চকচকে ভাব
            val shine = RectF(r.left + 5 * d, r.top + 3 * d, r.right - 5 * d, r.centerY() - 2 * d)
            paint.shader = LinearGradient(0f, shine.top, 0f, shine.bottom, 0x50FFFFFF,
                0x05FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(shine, radius * 0.7f, radius * 0.7f, paint)
            // কিনারা
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.6f * d
            paint.shader = edge
            canvas.drawPath(shape, paint)
            paint.shader = null
            if (arrows) {
                paint.strokeWidth = 2.4f * d
                for (i in 0..2) {
                    paint.color = if (i == 1) CYAN else PURPLE
                    val x = (18 + i * 10) * d
                    val y = r.centerY()
                    canvas.drawLine(r.left + x + 6 * d, y - 8 * d, r.left + x, y, paint)
                    canvas.drawLine(r.left + x, y, r.left + x + 6 * d, y + 8 * d, paint)
                    canvas.drawLine(r.right - x - 6 * d, y - 8 * d, r.right - x, y, paint)
                    canvas.drawLine(r.right - x, y, r.right - x - 6 * d, y + 8 * d, paint)
                }
            }
        }
    }
}
