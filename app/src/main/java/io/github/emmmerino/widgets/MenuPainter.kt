package io.github.emmmerino.widgets

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.time.LocalDate
import kotlin.math.min

/** A day's part of the widget, in dp. */
class Place(val meal: Art.Meal, val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * Köksplanen's week: tonight as a poster, with the plate (PlatePainter) running off the edge, and the
 * coming days with a small plate each. Drawn in dp on a canvas ArtPainter has already scaled.
 */
class MenuPainter(private val c: Canvas, private val fonts: ArtFonts, private val p: Palette, private val night: Boolean, private val w: Float, private val h: Float) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val plates = PlatePainter(c, night)

    private val poster = if (night) 0xFF1D4433 else 0xFF2D6A4D
    private val posterEnd = if (night) 0xFF14301F else 0xFF1F5240
    private val mustard = 0xFFF2C744
    private val ghost = mix(p.muted, p.surface, .55f)

    private val places = ArrayList<Place>()

    /** Draws the week and says where each day is, so a tap on a day can't miss what is drawn there. */
    fun draw(menu: Art.Menu, today: LocalDate): List<Place> {
        val week = menu.week(today)
        c.save()
        c.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w, h), CORNER, CORNER, Path.Direction.CW) })
        fill.color = p.surface.toInt(); c.drawRect(0f, 0f, w, h, fill)
        when {
            h < 105 -> row(week)
            w < 220 && h < 250 -> poster(week[0], RectF(0f, 0f, w, h))
            w < 220 -> { val top = min(h * .47f, 190f); poster(week[0], RectF(0f, 0f, w, top)); list(week.drop(1), RectF(10f, top + 6f, w - 10f, h - 8f)) }
            h < 205 && w < 290 -> { val top = h * .56f; banner(week[0], RectF(0f, 0f, w, top)); strip(week.drop(1), RectF(9f, top, w - 9f, h)) }
            h < 205 -> { val left = w * .43f; poster(week[0], RectF(0f, 0f, left, h)); list(week.drop(1), RectF(left + 11f, 8f, w - 12f, h - 8f)) }
            else -> {
                val top = (h * .42f).coerceIn(92f, 170f)
                banner(week[0], RectF(0f, 0f, w, top))
                val rest = RectF(12f, top + 8f, w - 12f, h - 9f)
                if (rest.height() >= 6 * 38f) list(week.drop(1), rest) else grid(week.drop(1), rest)
            }
        }
        c.restore()
        return places
    }

    private fun place(m: Art.Meal, l: Float, t: Float, r: Float, b: Float) {
        val left = l.coerceAtLeast(0f); val top = t.coerceAtLeast(0f)
        places += Place(m, left, top, r.coerceAtMost(w) - left, b.coerceAtMost(h) - top)
    }

    /** One row high: tonight, and in a wide widget the next days as plates. */
    private fun row(week: List<Art.Meal>) {
        val wide = w >= 260
        val part = if (wide) w * .6f else w
        ground(RectF(0f, 0f, part, h))
        place(week[0], 0f, 0f, part, h)
        val r = h * .56f
        c.save(); c.clipRect(0f, 0f, part, h)
        plates.draw(week[0].plate, r * .62f, h * .5f, r, 0xFF9CC4AE)
        c.restore()
        val x = r * 1.62f + 9f
        title(week[0], x, h / 2, part - x - 10f, if (h < 76) 15f else 17f, if (h < 62) 1 else 2)
        if (!wide) return
        strip(week.subList(1, 4), RectF(part + 7f, 0f, w - 7f, h))
    }

    /** Days side by side: a plate with the weekday under it. */
    private fun strip(days: List<Art.Meal>, b: RectF) {
        val step = b.width() / days.size
        val rad = min(step * .43f, (b.height() - 30f) / 2)
        days.forEachIndexed { i, m ->
            val cx = b.left + step * (i + .5f)
            place(m, cx - step / 2, b.top, cx + step / 2, b.bottom)
            val top = b.top + (b.height() - rad * 2 - 15f) / 2
            plates.draw(m.plate, cx, top + rad, rad, ghost)
            text(m.weekday, cx, top + rad * 2 + 13f, 10.5f, p.muted, fonts.figtree, 700, center = true)
        }
    }

    /** Tonight, upright: the plate from the top right corner, the words at the bottom. */
    private fun poster(m: Art.Meal, b: RectF) {
        ground(b)
        place(m, b.left, b.top, b.right, b.bottom)
        c.save(); c.clipRect(b.left, b.top, b.right, b.bottom)
        val (lines, size) = fit(m.title, if (b.height() < 145) 16.5f else (b.width() * .125f).coerceIn(16f, 21f), b.width() - 24f, 3)
        val words = lines.size * size * 1.04f + 17f + 12f
        val r = min(b.width() * .47f, (b.height() - words) * .60f)
        plates.draw(m.plate, b.right - r * .86f, b.top + r * .84f, r, 0xFF9CC4AE)
        var y = b.bottom - 13f - (lines.size - 1) * size * 1.04f
        label(m, b.left + 13f, y - size - 2f)
        for (l in lines) { text(l, b.left + 13f, y, size, 0xFFFFFFFF, fonts.bricolage); y += size * 1.04f }
        c.restore()
    }

    /** Tonight, lying down: the words to the left, the plate off the right edge. */
    private fun banner(m: Art.Meal, b: RectF) {
        ground(b)
        place(m, b.left, b.top, b.right, b.bottom)
        c.save(); c.clipRect(b.left, b.top, b.right, b.bottom)
        val r = min(b.height() * .66f, b.width() * .27f)
        val cx = b.right - r * .80f
        plates.draw(m.plate, cx, b.centerY() + b.height() * .06f, r, 0xFF9CC4AE)
        title(m, b.left + 17f, b.centerY(), cx - r - b.left - 25f, (b.height() * .21f).coerceIn(if (b.height() < 90) 16.5f else 20f, 27f), 3)
        c.restore()
    }

    private fun title(m: Art.Meal, x: Float, cy: Float, max: Float, large: Float, most: Int) {
        val (lines, size) = fit(m.title, large, max, most)
        val total = 13f + lines.size * size * 1.04f
        var y = cy - total / 2 + 10f
        label(m, x, y)
        y += size * 1.04f + 1f
        for (l in lines) { text(l, x, y, size, 0xFFFFFFFF, fonts.bricolage); y += size * 1.04f }
    }

    private fun label(m: Art.Meal, x: Float, y: Float) {
        text("Ikväll", x, y, 12f, mustard, fonts.figtree, 700)
        if (m.speed) bolt(x + width("Ikväll", 12f, fonts.figtree) + 9f, y - 4.3f, 13f)
    }

    /** The coming days under each other, as many as there is room for. */
    private fun list(days: List<Art.Meal>, b: RectF) {
        val n = min(days.size, (b.height() / 21f).toInt()).coerceAtLeast(1)
        val step = min(b.height() / n, 52f)
        val top = b.centerY() - step * n / 2
        val r = min(step * .46f, 21f)
        val size = (step * .30f).coerceIn(12f, 15f)
        for (i in 0 until n) {
            val cy = top + step * (i + .5f)
            place(days[i], b.left - 9f, cy - step / 2, b.right + 12f, cy + step / 2)
            if (i > 0) { fill.color = p.line.toInt(); c.drawRect(b.left + r * 2 + 8f, cy - step / 2 - .3f, b.right, cy - step / 2 + .4f, fill) }
            day(days[i], b.left + r, cy, r, b.right, size, beside = true)
        }
    }

    /** The coming days in two columns, each with its name in one or two lines. */
    private fun grid(days: List<Art.Meal>, b: RectF) {
        val rows = 3
        val cw = (b.width() - 10f) / 2; val rh = b.height() / rows
        val r = min(rh * .46f, 22f)
        days.take(rows * 2).forEachIndexed { i, m ->
            val x = b.left + (i / rows) * (cw + 10f)
            place(m, x - 5f, b.top + rh * (i % rows), x + cw + 5f, b.top + rh * (i % rows + 1))
            day(m, x + r, b.top + rh * (i % rows + .5f), r, x + cw, if (rh >= 46f) 13f else 12f, beside = false)
        }
    }

    private fun day(m: Art.Meal, cx: Float, cy: Float, r: Float, right: Float, large: Float, beside: Boolean) {
        plates.draw(m.plate, cx, cy, r, ghost)
        val x = cx + r + 8f
        val ink = if (m.plate == null) p.muted else p.ink
        if (beside) {
            val col = width("Mån", large, fonts.bricolage) + 7f
            text(m.weekday, x, cy + large * .36f, large, p.accent, fonts.bricolage)
            // Two lines when the row is high enough, so long names are not cut.
            val (lines, size) = fit(m.title, large, right - x - col - (if (m.speed) 14f else 0f), if (r >= 17f) 2 else 1, fonts.figtree, .86f)
            var y = cy + size * .36f - (lines.size - 1) * size * .56f
            for (l in lines) { text(l, x + col, y, size, ink, fonts.figtree, 600); y += size * 1.12f }
            if (m.speed) bolt(right - 5f, cy, large)
        } else {
            val (lines, size) = fit(m.title, large, right - x, if (r >= 19f) 2 else 1, fonts.figtree, .86f)
            val total = 11f + lines.size * size * 1.1f
            var y = cy - total / 2 + 9.5f
            text(m.weekday, x, y, 11f, p.accent, fonts.bricolage)
            if (m.speed) bolt(x + width(m.weekday, 11f, fonts.bricolage) + 8f, y - 4f, 11f)
            y += size * 1.1f
            for (l in lines) { text(l, x, y, size, ink, fonts.figtree, 600); y += size * 1.1f }
        }
    }

    // ---------- Drawing ----------

    private fun ground(b: RectF) {
        fill.shader = LinearGradient(b.left, b.top, b.right, b.bottom, poster.toInt(), posterEnd.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(b.left, b.top, b.right, b.bottom, fill)
        fill.shader = null
    }

    /** Speed dinner's bolt, [s] high. */
    private fun bolt(cx: Float, cy: Float, s: Float) {
        fill.color = (if (night) mustard else 0xFFE6B52E).toInt()
        c.drawPath(Path().apply {
            moveTo(cx + s * .12f, cy - s * .5f); lineTo(cx - s * .32f, cy + s * .1f); lineTo(cx - s * .03f, cy + s * .1f)
            lineTo(cx - s * .12f, cy + s * .5f); lineTo(cx + s * .32f, cy - s * .12f); lineTo(cx + s * .03f, cy - s * .12f); close()
        }, fill)
    }

    private fun paint(size: Float, face: Typeface, weight: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        if (face === fonts.figtree) fontVariationSettings = "'wght' $weight"
        textSize = size
        isSubpixelText = true
    }

    private fun width(s: String, size: Float, face: Typeface) = paint(size, face, 700).measureText(s)

    private fun text(s: String, x: Float, y: Float, size: Float, color: Long, face: Typeface, weight: Int = 700, center: Boolean = false) {
        val pt = paint(size, face, weight).apply { this.color = color.toInt() }
        c.drawText(s, if (center) x - pt.measureText(s) / 2 else x, y, pt)
    }

    /** The words and the size they fit in: a little smaller, down to [least], before anything is cut. */
    private fun fit(s: String, size: Float, max: Float, most: Int, face: Typeface = fonts.bricolage, least: Float = .7f): Pair<List<String>, Float> {
        for (k in 0..6) {
            val z = size * (1f - (1f - least) * k / 6)
            val lines = wrap(s, z, max, most, face)
            if (lines.none { it.endsWith("…") }) return lines to z
        }
        val z = size * (1f + least) / 2
        return wrap(s, z, max, most, face) to z
    }

    /** The words in at most [most] lines of [max] dp; what doesn't fit ends in "…". A single long word is cut the same way. */
    private fun wrap(s: String, size: Float, max: Float, most: Int, face: Typeface): List<String> {
        val pt = paint(size, face, if (face === fonts.figtree) 600 else 700)
        val lines = ArrayList<String>()
        var line = ""
        val words = s.trim().split(Regex("\\s+"))
        for ((i, word) in words.withIndex()) {
            val longer = if (line.isEmpty()) word else "$line $word"
            if (line.isEmpty() || pt.measureText(longer) <= max) { line = longer; continue }
            if (lines.size == most - 1) { line = (listOf(line) + words.drop(i)).joinToString(" "); break }
            lines += line; line = word
        }
        lines += line
        return lines.map { l ->
            var cut = l
            while (cut.length > 1 && pt.measureText(cut) > max) cut = cut.removeSuffix("…").dropLast(1).trimEnd() + "…"
            // "Kyckling med…" reads better as "Kyckling…".
            if (cut != l) cut.replace(Regex(" (med|och|i|\\+)…$"), "…") else cut
        }
    }

    private companion object {
        const val CORNER = 24f

        fun mix(a: Long, b: Long, share: Float): Long {
            fun ch(s: Int) = ((((a shr s) and 0xFF) * share + ((b shr s) and 0xFF) * (1 - share)).toLong().coerceIn(0, 255)) shl s
            return 0xFF000000 or ch(16) or ch(8) or ch(0)
        }
    }
}
