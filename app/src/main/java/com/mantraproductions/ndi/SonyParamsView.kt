package com.mantraproductions.ndi

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * v224, THE α7 V NOTATION IN THE STATUS BAND (Marko, 13.12.2026: "Any icons which Sony camera already designed for their menu
 * system, transfer here ... the same icon, the same look, the same icon arrangement ... to both camera apps").
 *
 * The middle of the status band (between the outputs and the battery) drawn with [SonyIcons], copied unchanged from Streamer
 * Companion, in the order of the α7 V's own lines (Help Guide p.52): the focus mode badge (AF-C / M F) and the distance,
 * then the exposure group [1/50  F1.9] [±0.0] [ISO AUTO], then white balance (AWB, or the K box and the Kelvin), SteadyShot
 * ON/OFF and the lens (the Clear Image Zoom magnifier and 0.7x / 1x / 2x). A tap on a value opens its quick control
 * ([onTap] gets 0 ISO, 1 shutter, 2 focus, 3 white balance, 4 SteadyShot), as the text line of 7.12.2026 did.
 */
class SonyParamsView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {
    private val d = c.resources.displayMetrics.density
    var focusMode = "AF-C"; var focusDist = ""
    var shutter = "--"; var fNumber: Float? = null
    var ev = 0f; var evShown = true
    var iso: Int? = null; var isoAuto = true
    var wbAuto = true; var kelvin = 5600
    var steady = true; var steadyShown = true
    var zoom = ""
    var onTap: ((Int) -> Unit)? = null

    /** Where each tappable value was drawn: x from, x to, the control. */
    private val spans = ArrayList<Triple<Float, Float, Int>>()

    override fun onDraw(cv: Canvas) {
        spans.clear()
        h = height * 0.40f
        pass(cv, false).let { total -> if (total > width) h *= (width / total).coerceAtLeast(0.62f) }   // the whole line, smaller, never cut
        val total = pass(cv, false)
        start = ((width - total) / 2f).coerceAtLeast(2f * d)
        cv.save(); cv.clipRect(0f, 0f, width.toFloat(), height.toFloat())
        pass(cv, true)
        cv.restore()
    }
    private var h = 0f

    private fun pass(cv: Canvas, draw: Boolean): Float {
        val y = height / 2f
        val gap = 5f * d
        val W = Color.WHITE
        run {
            val c = if (draw) cv else scratch
            var x = if (draw) start else 0f
            fun span(control: Int, w: Float) { if (draw) spans += Triple(x, x + w, control); x += w + gap }
            // focus mode badge and distance
            var fw = SonyIcons.focusMode(c, focusMode, x, y, h * 0.9f)
            if (focusDist.isNotEmpty()) fw += 3f * d + SonyIcons.label(c, focusDist, x + fw + 3f * d, y, h, W)
            span(2, fw)
            // [shutter  F]
            val g = 4f * d
            var sw = SonyIcons.label(c, shutter, x + g, y, h, W)
            fNumber?.let { sw += 6f * d + SonyIcons.label(c, String.format(java.util.Locale.ROOT, "F%.1f", it), x + g + sw + 6f * d, y, h, W) }
            if (draw) SonyIcons.frame(c, x, y, sw + 2 * g, h)
            span(1, sw + 2 * g)
            // [±EV]
            if (evShown) {
                val ew = SonyIcons.exposureComp(c, ev, x + g, y, h, W, Color.rgb(11, 13, 16))
                if (draw) SonyIcons.frame(c, x, y, ew + 2 * g, h)
                span(-1, ew + 2 * g)
            }
            // [ISO]
            val iw = SonyIcons.iso(c, if (isoAuto) null else iso, isoAuto, x + g, y, h, W)
            var isoW = iw + 2 * g
            if (draw) SonyIcons.frame(c, x, y, isoW, h)
            if (isoAuto && iso != null) isoW += 3f * d + SonyIcons.label(c, "$iso", x + isoW + 3f * d, y, h * 0.8f, Color.rgb(200, 200, 200))
            span(0, isoW)
            // white balance
            span(3, SonyIcons.whiteBalance(c, if (wbAuto) -1 else 7, kelvin, x, y, h, W))
            // SteadyShot
            if (steadyShown) span(4, SonyIcons.steadyShot(c, steady, x, y, h * 1.15f, W))
            // the lens
            if (zoom.isNotEmpty()) {
                val zw = SonyIcons.zoom(c, x, y, h, W)
                span(-1, zw + 2f * d + SonyIcons.label(c, zoom, x + zw + 2f * d, y, h, W))
            }
            return x - gap - (if (draw) start else 0f)
        }
    }
    private var start = 0f
    private val scratch = Canvas(android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888))

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            spans.firstOrNull { e.x >= it.first - 3f * d && e.x <= it.second + 3f * d && it.third >= 0 }?.let { onTap?.invoke(it.third) }
            performClick()
            return true
        }
        return super.onTouchEvent(e)
    }

    override fun performClick(): Boolean { super.performClick(); return true }
}
