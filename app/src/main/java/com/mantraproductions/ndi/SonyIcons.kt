package com.mantraproductions.ndi

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/**
 * SonyIcons: the α7 V monitor's notation and symbols, REDRAWN as vectors (nothing cut from the Help Guide), so the camera page
 * reads like the camera Marko holds (Marko 13.12.2026: "Any icons which Sony camera already designed for their menu system,
 * transfer here ... the same icon, the same look, the same icon arrangement").
 * Self-contained (android.graphics only): copied UNCHANGED into Mantra Manual Camera; only the package line differs.
 * Reference: Sony ILCE-7M5 Help Guide (EN), p.52 "Basic icons displayed on the monitor", pp.626-629 still icons,
 * pp.631-633 movie icons. The mapping table is docs/SONY_ICONS.md.
 *
 * Every function draws at (x, y) = the LEFT edge, vertical CENTRE, with a cap height [h] in pixels, in [color],
 * and returns the width it used, so a status line is laid out by adding widths (as the camera's own lines are).
 */
object SonyIcons {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    /** Sony's monitor face is a bold, slightly condensed sans; the closest on every Android is sans-serif-condensed bold. */
    val FACE: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)

    private fun text(c: Canvas, s: String, x: Float, y: Float, h: Float, color: Int, scaleX: Float = 0.92f): Float {
        p.reset(); p.isAntiAlias = true; p.typeface = FACE; p.color = color; p.textSize = h * 1.36f; p.textScaleX = scaleX
        val fm = p.fontMetrics
        c.drawText(s, x, y - (fm.ascent + fm.descent) / 2f, p)
        return p.measureText(s)
    }
    private fun stroke(color: Int, w: Float) { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = color; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND }
    private fun fill(color: Int) { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = color }

    /** Plain monitor text (shutter "1/50", "F1.9", "±0.0", "5600K", time code ...). */
    fun label(c: Canvas, s: String, x: Float, y: Float, h: Float, color: Int = Color.WHITE): Float = text(c, s, x, y, h, color)

    /** Focus mode: the INVERTED badge of the α7 V ("AF-C", "AF-S", "DMF", "MF"): a filled block with the letters cut out. */
    fun focusMode(c: Canvas, mode: String, x: Float, y: Float, h: Float, color: Int = Color.WHITE, ground: Int = Color.BLACK): Float {
        p.reset(); p.typeface = FACE; p.textSize = h * 1.2f; p.textScaleX = 0.9f
        val tw = p.measureText(if (mode == "MF") "M F" else mode)
        val pad = h * 0.28f; val w = tw + pad * 2; val bh = h * 1.32f
        fill(color); c.drawRect(x, y - bh / 2, x + w, y + bh / 2, p)
        p.reset(); p.isAntiAlias = true; p.typeface = FACE; p.textSize = h * 1.2f; p.textScaleX = 0.9f; p.color = ground
        val fm = p.fontMetrics
        c.drawText(if (mode == "MF") "M F" else mode, x + pad, y - (fm.ascent + fm.descent) / 2f, p)
        return w
    }

    /** SteadyShot: the open hand between shake marks. State by colour only: green #33D17A when on, [color] when off (p.52 item 4). */
    fun steadyShot(c: Canvas, on: Boolean, x: Float, y: Float, h: Float, color: Int = Color.WHITE): Float {
        val s = h / 10f
        val cx = x + 7f * s
        val ink = if (on) Color.rgb(0x33, 0xD1, 0x7A) else color
        // the shake marks: two short arcs either side
        stroke(ink, 0.9f * s)
        c.drawArc(RectF(cx - 7f * s, y - 3.5f * s, cx - 3.5f * s, y + 3.5f * s), 120f, 120f, false, p)
        c.drawArc(RectF(cx - 9f * s, y - 4.5f * s, cx - 5f * s, y + 4.5f * s), 120f, 120f, false, p)
        c.drawArc(RectF(cx + 3.5f * s, y - 3.5f * s, cx + 7f * s, y + 3.5f * s), -60f, 120f, false, p)
        c.drawArc(RectF(cx + 5f * s, y - 4.5f * s, cx + 9f * s, y + 4.5f * s), -60f, 120f, false, p)
        // the hand: palm and four fingers, thumb out to the left
        fill(ink)
        c.drawRoundRect(RectF(cx - 2.6f * s, y - 0.5f * s, cx + 2.6f * s, y + 4.6f * s), 1.6f * s, 1.6f * s, p)
        for (k in 0 until 4) {
            val fx = cx - 2.4f * s + k * 1.4f * s
            c.drawRoundRect(RectF(fx, y - 4.6f * s + (if (k == 0 || k == 3) 0.8f * s else 0f), fx + 1.15f * s, y + 0.5f * s), 0.6f * s, 0.6f * s, p)
        }
        val thumb = Path().apply { moveTo(cx - 2.6f * s, y + 1.8f * s); lineTo(cx - 4.4f * s, y - 0.6f * s); lineTo(cx - 3.6f * s, y - 1.2f * s); lineTo(cx - 2.2f * s, y + 0.2f * s); close() }
        c.drawPath(thumb, p)
        // width from x to the right-hand shake mark (no text any more)
        return 16f * s
    }

    /** Exposure compensation: the square split by its diagonal, + in the upper left, − in the lower right; then the value. */
    fun exposureComp(c: Canvas, ev: Float, x: Float, y: Float, h: Float, color: Int = Color.WHITE, ground: Int = Color.BLACK): Float {
        val a = h * 1.05f
        val r = RectF(x, y - a / 2, x + a, y + a / 2)
        fill(color)
        c.drawPath(Path().apply { moveTo(r.left, r.top); lineTo(r.right, r.top); lineTo(r.left, r.bottom); close() }, p)
        stroke(color, h * 0.1f); c.drawRect(r, p)
        stroke(ground, h * 0.12f)
        c.drawLine(r.left + a * 0.14f, r.top + a * 0.3f, r.left + a * 0.42f, r.top + a * 0.3f, p); c.drawLine(r.left + a * 0.28f, r.top + a * 0.16f, r.left + a * 0.28f, r.top + a * 0.44f, p)
        stroke(color, h * 0.12f)
        c.drawLine(r.right - a * 0.42f, r.bottom - a * 0.26f, r.right - a * 0.14f, r.bottom - a * 0.26f, p)
        val v = if (ev == 0f) "±0.0" else String.format(java.util.Locale.ROOT, "%+.1f", ev).replace('-', '−')
        return a + h * 0.45f + text(c, v, x + a + h * 0.45f, y, h, color)
    }

    /** ISO: "ISO AUTO" when the camera chooses, "ISO 400" when it is set (pp.628, 632). */
    fun iso(c: Canvas, value: Int?, auto: Boolean, x: Float, y: Float, h: Float, color: Int = Color.WHITE): Float =
        text(c, if (auto && value == null) "ISO AUTO" else if (auto) "ISO AUTO $value" else "ISO $value", x, y, h, color)

    /** The battery of the α7 V: the outline with its nub on the LEFT and the percentage inside. */
    fun battery(c: Canvas, pct: Int, x: Float, y: Float, h: Float, color: Int = Color.WHITE): Float {
        p.reset(); p.typeface = FACE; p.textSize = h * 1.0f; p.textScaleX = 0.88f
        val tw = p.measureText("$pct%")
        val nub = h * 0.22f; val w = tw + h * 0.5f; val bh = h * 1.3f
        fill(color); c.drawRect(x, y - bh * 0.22f, x + nub, y + bh * 0.22f, p)
        stroke(color, h * 0.11f); c.drawRect(x + nub, y - bh / 2, x + nub + w, y + bh / 2, p)
        if (pct <= 15) { fill(Color.rgb(255, 59, 48)); c.drawRect(x + nub + h * 0.12f, y - bh / 2 + h * 0.12f, x + nub + h * 0.4f, y + bh / 2 - h * 0.12f, p) }
        p.reset(); p.isAntiAlias = true; p.typeface = FACE; p.textSize = h * 1.0f; p.textScaleX = 0.88f; p.color = color
        val fm = p.fontMetrics; c.drawText("$pct%", x + nub + h * 0.25f, y - (fm.ascent + fm.descent) / 2f, p)
        return nub + w
    }

    /** The movie tally: "REC" on a red ground while recording/streaming, "STBY" otherwise (p.631 "STBY REC"). */
    fun tally(c: Canvas, live: Boolean, x: Float, y: Float, h: Float): Float {
        if (!live) return text(c, "STBY", x, y, h, Color.WHITE)
        p.reset(); p.typeface = FACE; p.textSize = h * 1.36f; p.textScaleX = 0.92f
        val w = p.measureText("REC") + h * 0.6f
        fill(Color.rgb(220, 30, 30)); c.drawRoundRect(RectF(x, y - h * 0.8f, x + w, y + h * 0.8f), h * 0.15f, h * 0.15f, p)
        text(c, "REC", x + h * 0.3f, y, h, Color.WHITE)
        return w
    }

    /** Focus area "Wide": the four corner brackets with the dotted centre ("[ ]" of p.628). */
    fun focusAreaWide(c: Canvas, x: Float, y: Float, h: Float, color: Int = Color.WHITE): Float {
        val w = h * 1.5f; val t = h * 0.65f; val r = RectF(x, y - t, x + w, y + t); val k = h * 0.35f
        stroke(color, h * 0.11f)
        c.drawLines(floatArrayOf(r.left, r.top, r.left + k, r.top, r.left, r.top, r.left, r.top + k,
            r.right, r.top, r.right - k, r.top, r.right, r.top, r.right, r.top + k,
            r.left, r.bottom, r.left + k, r.bottom, r.left, r.bottom, r.left, r.bottom - k,
            r.right, r.bottom, r.right - k, r.bottom, r.right, r.bottom, r.right, r.bottom - k), p)
        stroke(color, h * 0.09f)
        c.drawLines(floatArrayOf(r.centerX() - h * 0.2f, r.centerY(), r.centerX() + h * 0.2f, r.centerY(), r.centerX(), r.centerY() - h * 0.2f, r.centerX(), r.centerY() + h * 0.2f), p)
        return w
    }

    /**
     * White balance, the α7 V row of p.628: AWB, Daylight (sun), Shade (house casting a shadow), Cloudy (cloud),
     * Incandescent (bulb), Fluorescent (tube, with its number), Kelvin ("K" in a box + the value), and the Android-only
     * Twilight drawn as the sun on the horizon. [mode] = ManualCamera's: -1 AWB, 0 incandescent, 1 warm fluorescent,
     * 2 fluorescent, 3 daylight, 4 cloudy, 5 shade, 6 twilight, 7 Kelvin.
     */
    fun whiteBalance(c: Canvas, mode: Int, kelvin: Int, x: Float, y: Float, h: Float, color: Int = Color.WHITE): Float {
        val s = h / 10f
        when (mode) {
            -1 -> return text(c, "AWB", x, y, h, color)
            3 -> { // daylight: a filled sun with eight rays
                val cx = x + 7f * s
                fill(color); c.drawCircle(cx, y, 3.2f * s, p)
                stroke(color, 1.1f * s)
                for (k in 0 until 8) { val a = Math.toRadians(k * 45.0); c.drawLine(cx + (4.6f * s * Math.cos(a)).toFloat(), y + (4.6f * s * Math.sin(a)).toFloat(), cx + (6.6f * s * Math.cos(a)).toFloat(), y + (6.6f * s * Math.sin(a)).toFloat(), p) }
                return 14f * s
            }
            5 -> { // shade: a house with the shadow lines falling to its right
                fill(color)
                c.drawPath(Path().apply { moveTo(x, y + 4.5f * s); lineTo(x, y - 0.5f * s); lineTo(x + 4.5f * s, y - 5f * s); lineTo(x + 9f * s, y - 0.5f * s); lineTo(x + 9f * s, y + 4.5f * s); close() }, p)
                fill(Color.BLACK); c.drawRect(x + 3.2f * s, y + 0.8f * s, x + 5.8f * s, y + 4.5f * s, p)
                stroke(color, 0.9f * s)
                for (k in 0 until 3) c.drawLine(x + 9.5f * s + k * 1.6f * s, y + 4.5f * s, x + 12f * s + k * 1.6f * s, y + 1.2f * s, p)
                c.drawLine(x + 9f * s, y + 4.5f * s, x + 15f * s, y + 4.5f * s, p)
                return 15.5f * s
            }
            4 -> { // cloudy: the cloud
                fill(color)
                c.drawCircle(x + 4f * s, y + 1.2f * s, 3.2f * s, p); c.drawCircle(x + 8f * s, y - 1.4f * s, 4.2f * s, p); c.drawCircle(x + 11.6f * s, y + 1.4f * s, 3f * s, p)
                c.drawRect(x + 4f * s, y + 1.2f * s, x + 11.6f * s, y + 4.4f * s, p)
                return 15f * s
            }
            0 -> { // incandescent: the bulb with rays
                val cx = x + 7f * s
                stroke(color, 1f * s); c.drawCircle(cx, y - 0.8f * s, 2.8f * s, p)
                fill(color); c.drawRect(cx - 1.4f * s, y + 2.2f * s, cx + 1.4f * s, y + 4.4f * s, p)
                stroke(color, 0.9f * s)
                for (a in listOf(180.0, 225.0, 270.0, 315.0, 0.0)) { val r = Math.toRadians(a); c.drawLine(cx + (4.2f * s * Math.cos(r)).toFloat(), y - 0.8f * s + (4.2f * s * Math.sin(r)).toFloat(), cx + (6f * s * Math.cos(r)).toFloat(), y - 0.8f * s + (6f * s * Math.sin(r)).toFloat(), p) }
                return 14f * s
            }
            1, 2 -> { // fluorescent: the tube with rays, and its number (Sony: −1 warm white, 0 cool white)
                stroke(color, 0.9f * s)
                for (k in 0 until 4) c.drawLine(x + 1f * s + k * 2.6f * s, y - 5f * s, x + 1f * s + k * 2.6f * s, y - 3f * s, p)
                fill(color); c.drawRect(x, y - 2.2f * s, x + 9.5f * s, y + 0.6f * s, p)
                stroke(color, 0.9f * s)
                for (k in 0 until 4) c.drawLine(x + 1f * s + k * 2.6f * s, y + 1.6f * s, x + 0.2f * s + k * 2.6f * s, y + 4f * s, p)
                return 10.5f * s + text(c, if (mode == 1) "−1" else "0", x + 10.5f * s, y, h * 0.8f, color)
            }
            6 -> { // twilight (Android has it, the α7 V does not): the half sun on the horizon
                stroke(color, 1f * s)
                c.drawArc(RectF(x + 2f * s, y - 3f * s, x + 10f * s, y + 5f * s), 180f, 180f, false, p)
                c.drawLine(x, y + 1f * s, x + 12f * s, y + 1f * s, p)
                for (a in listOf(200.0, 240.0, 270.0, 300.0, 340.0)) { val r = Math.toRadians(a); c.drawLine(x + 6f * s + (5.4f * s * Math.cos(r)).toFloat(), y + 1f * s + (5.4f * s * Math.sin(r)).toFloat(), x + 6f * s + (7.2f * s * Math.cos(r)).toFloat(), y + 1f * s + (7.2f * s * Math.sin(r)).toFloat(), p) }
                return 13f * s
            }
            else -> { // Kelvin: "K" in its little box, then the value (p.628 "7500K")
                stroke(color, 0.8f * s); c.drawRect(x, y - 4.6f * s, x + 6f * s, y + 1.4f * s, p)
                text(c, "K", x + 1.2f * s, y - 1.6f * s, h * 0.45f, color)
                return 7f * s + text(c, "${kelvin}K", x + 7f * s, y, h, color)
            }
        }
    }

    /** Clear Image Zoom ("C" + the magnifier with +), for the lens keys (p.630). */
    fun zoom(c: Canvas, x: Float, y: Float, h: Float, color: Int = Color.WHITE): Float {
        val s = h / 10f
        stroke(color, 1.2f * s); c.drawCircle(x + 5f * s, y - 1f * s, 3.6f * s, p)
        c.drawLine(x + 7.6f * s, y + 1.6f * s, x + 10f * s, y + 4f * s, p)
        stroke(color, 0.9f * s); c.drawLine(x + 3.4f * s, y - 1f * s, x + 6.6f * s, y - 1f * s, p); c.drawLine(x + 5f * s, y - 2.6f * s, x + 5f * s, y + 0.6f * s, p)
        return 10.5f * s
    }

    /** The boxed group of the bottom line (p.52: "1/250  F4.0", "[±] ±0.0", "ISO AUTO" each in its thin frame). */
    fun frame(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int = Color.WHITE) {
        stroke(color, h * 0.08f); c.drawRect(x, y - h * 0.85f, x + w, y + h * 0.85f, p)
    }
}
