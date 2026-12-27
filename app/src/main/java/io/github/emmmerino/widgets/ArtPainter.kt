package io.github.emmmerino.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The sites' fonts: Archivo (Run Log), Bricolage Grotesque and Figtree (Köksplanen), Quicksand (the example tag). */
class ArtFonts(val archivo: Typeface, val figtree: Typeface, val quicksand: Typeface, val bricolage: Typeface)

/**
 * Draws an [Art] for one widget size and one mode (light or dark). All measures are in dp; the canvas
 * is scaled to pixels. [tag]: a word on a tag at the top, when the data is only an example.
 */
class ArtPainter(private val fonts: ArtFonts, private val p: Palette, private val night: Boolean, private val w: Float, private val h: Float, private val tag: String? = null) {
    private lateinit var c: Canvas
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** Where each day ended up in the picture just drawn, for the widget's taps. */
    var places: List<Place> = emptyList()
        private set

    fun draw(art: Art, scale: Float): Bitmap {
        val bmp = Bitmap.createBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        c = Canvas(bmp)
        c.scale(scale, scale)
        when (art) {
            is Art.Goals -> goals(art)
            is Art.Menu -> places = MenuPainter(c, fonts, p, night, w, h).draw(art, LocalDate.now())
        }
        if (tag != null) {
            val tw = paint(9.5f, 0, fonts.quicksand).measureText(tag) + 14f
            round(RectF((w - tw) / 2, 2f, (w + tw) / 2, 16f), 7f, p.ink)
            text(tag, w / 2, 12.3f, 9.5f, p.surface, fonts.quicksand, align = Align.CENTER)
        }
        return bmp
    }

    // ---------- Run Log: today on the infield, the week's goals as lanes ----------

    private fun goals(a: Art.Goals) {
        round(RectF(0f, 0f, w, h), CORNER, a.field.of(night))
        val m = 9f
        when {
            h < 100f -> goalsRow(a)
            // Tall: the goals in a row under the track, as in the app.
            h >= 200f && w >= 260f -> {
                val under = 40f
                val th = min(h - m - under, (w - 2 * m) * .72f)
                val top = (h - th - under + m) / 2
                infield(a, lanes(a, RectF(m, top, w - m, top + th), if (h >= 300f) 20f else 15f))
                val widths = a.goals.map { 25f + goalWidth(it, 17f) }
                val gap = (w - 32f - widths.sum()) / (a.goals.size - 1).coerceAtLeast(1)
                var x = 16f
                a.goals.forEachIndexed { i, g -> goal(a, i, g, x, top + th + under / 2 - 1f, 17f); x += widths[i] + gap }
            }
            w >= 300f -> {
                val right = 25f + (a.goals.maxOfOrNull { goalWidth(it, 17f) } ?: 0f)
                val tw = min(w - m - 11f - right - 12f, (h - 2 * m) * 1.6f)
                infield(a, lanes(a, RectF(m, m, m + tw, h - m), 10f))
                val x = m + tw + (w - m - tw - right) / 2
                a.goals.forEachIndexed { i, g -> goal(a, i, g, x, h / 2 + (i - (a.goals.size - 1) / 2f) * 31f, 17f) }
            }
            else -> infield(a, lanes(a, RectF(m, m, w - m, h - m), if (w < 200f) 8f else 9f))
        }
    }

    /** One row high: the track without words, and the words beside it. */
    private fun goalsRow(a: Art.Goals) {
        val small = w < 220f
        var x = 16f
        if (!small) {
            val m = 10f
            val r = RectF(m, m, m + (h - 2 * m) * 1.4f, h - m)
            lanes(a, r, r.height() * .11f)
            x = r.right + 14f
        }
        val room = w - x - 14f
        val (lines, size) = fit(a.title, if (small) 15f else 17f, room, 22f, 1)
        if (size < 11.5f) { // a long session on a small widget: only that, on two lines
            val (two, large) = fit(a.title, 15f, room, 40f, 2)
            two.forEachIndexed { i, l -> text(l, x, h / 2 + large * (.35f + 1.12f * (i - (two.size - 1) / 2f)), large, ON_FIELD, fonts.archivo, 720, 104, max = room) }
            return
        }
        text(lines[0], x, h / 2 - 3f, size, ON_FIELD, fonts.archivo, 720, 104, max = room)
        val load = a.goals.firstOrNull()?.let { said(it) }
        val under = if (small) load ?: a.sub.orEmpty() else a.goals.joinToString("  ·  ") { said(it) }
        text(under, x, h / 2 + 15f, 12f, SOFT, fonts.archivo, 540, max = room)
    }

    /** Draws a lane per goal in [r], filled as far as it has come, and returns what's inside them. */
    private fun lanes(a: Art.Goals, r: RectF, lane: Float): Lap {
        val gap = lane * .25f
        val n = a.goals.size
        // Half round ends on a wide track, softer corners on a square one.
        val outer = r.height() / 2 * if (r.width() > r.height() * 1.25f) 1f else .76f
        a.goals.forEachIndexed { i, g ->
            val d = lane / 2 + (n - 1 - i) * (lane + gap)
            val lap = Lap(grow(r, -d), outer - d)
            lap.stroke(0f, 1f, lane, a.lane.of(night))
            if (g.share > .01f) lap.stroke(0f, g.share, lane, ON_FIELD)
        }
        val d = n * lane + (n - 1) * gap
        // The start line, across every lane where the home straight ends.
        line.color = ON_FIELD.toInt(); line.strokeWidth = 1.6f
        c.drawLine(r.right - outer, r.bottom - d, r.right - outer, r.bottom, line)
        return Lap(grow(r, -d), (outer - d).coerceAtLeast(2f))
    }

    private fun infield(a: Art.Goals, inside: Lap) {
        val r = inside.r
        val room = r.width() - inside.radius * .5f - 4f
        val sub = a.sub?.takeIf { r.height() >= 44f }
        val large = (r.height() * .17f).coerceIn(10.5f, 15f)
        val subSize = if (sub == null) 0f else min(large, large * room / paint(large, 0, fonts.archivo, 520).measureText(sub)).coerceAtLeast(9f)
        val subH = if (sub == null) 0f else subSize * 1.35f
        val (lines, size) = fit(a.title, (r.height() * .3f).coerceIn(12f, 30f), room, r.height() * .86f - subH, if (r.width() < 100f) 3 else 2)
        val lead = size * 1.08f
        var y = r.centerY() - (lead * lines.size + subH) / 2 + size * .84f
        for (l in lines) { text(l, r.centerX(), y, size, ON_FIELD, fonts.archivo, 720, 104, Align.CENTER, room); y += lead }
        if (sub != null) text(sub, r.centerX(), y - size * .84f + subSize * 1.15f, subSize, SOFT, fonts.archivo, 520, align = Align.CENTER, max = room)
    }

    private fun said(g: Art.Goal) = "${g.now}/${g.want} ${g.unit}"

    private fun goalWidth(g: Art.Goal, size: Float) =
        paint(size, 0, fonts.archivo, 720, 108).measureText("${g.now}") + paint(size * .69f, 0, fonts.archivo, 540).measureText("/${g.want} ${g.unit}")

    /** The lane's number on a tile, white once the goal is reached, and how far it has come: "110/305 TSS". */
    private fun goal(a: Art.Goals, i: Int, g: Art.Goal, x: Float, cy: Float, size: Float) {
        round(RectF(x, cy - 9f, x + 18f, cy + 9f), 5.5f, if (g.done) ON_FIELD else a.lane.of(night))
        text("${i + 1}", x + 9f, cy + 4f, 11f, if (g.done) a.field.of(night) else ON_FIELD, fonts.archivo, 700, align = Align.CENTER)
        text("${g.now}", x + 25f, cy + size * .35f, size, ON_FIELD, fonts.archivo, 720, 108)
        text("/${g.want} ${g.unit}", x + 25f + paint(size, 0, fonts.archivo, 720, 108).measureText("${g.now}"), cy + size * .35f, size * .69f, SOFT, fonts.archivo, 540)
    }

    /**
     * Breaks [s] over at most [most] lines so it can be as large as possible, up to [large], in [room] by [high].
     * "3 × 8 min" and "12.9 km" stay together.
     */
    private fun fit(s: String, large: Float, room: Float, high: Float, most: Int): Pair<List<String>, Float> {
        val words = TOGETHER.replace(s) { it.value.replace(' ', '\u00A0') }.split(' ').filter { it.isNotEmpty() }
        val pt = paint(100f, 0, fonts.archivo, 720, 104)
        var best = listOf(s) to 0f
        fun look(from: Int, lines: List<String>, count: Int) {
            if (lines.size == count - 1) {
                val all = lines + words.subList(from, words.size).joinToString(" ")
                val size = min(min(large, room / (all.maxOf { pt.measureText(it) } / 100f)), high / (count * 1.08f))
                // An extra line only when it makes the words clearly larger.
                if (size > best.second * if (count > best.first.size) 1.04f else 1f) best = all to size
            } else for (to in from + 1..words.size - (count - lines.size - 1)) look(to, lines + words.subList(from, to).joinToString(" "), count)
        }
        for (count in 1..min(most, words.size)) look(0, emptyList(), count)
        return best.first to best.second.coerceAtLeast(9f)
    }

    /** A lap round a rectangle with round corners, run the way tracks are: anticlockwise from the end of the home straight. */
    private inner class Lap(val r: RectF, val radius: Float) {
        private val pts = ArrayList<FloatArray>()
        private val dist = ArrayList<Float>()

        init {
            fun bend(cx: Float, cy: Float, from: Double) {
                for (i in 0..24) { val a = from - PI / 2 * i / 24; add(cx + radius * cos(a).toFloat(), cy + radius * sin(a).toFloat()) }
            }
            bend(r.right - radius, r.bottom - radius, PI / 2)
            bend(r.right - radius, r.top + radius, 0.0)
            bend(r.left + radius, r.top + radius, -PI / 2)
            bend(r.left + radius, r.bottom - radius, -PI)
            add(r.right - radius, r.bottom)
        }

        private fun add(x: Float, y: Float) {
            val q = pts.lastOrNull()
            dist.add(if (q == null) 0f else dist.last() + kotlin.math.hypot(x - q[0], y - q[1]))
            pts.add(floatArrayOf(x, y))
        }

        fun at(t: Float): Pair<Float, Float> {
            val d = t.coerceIn(0f, 1f) * dist.last()
            val i = dist.indexOfFirst { it >= d }.coerceAtLeast(1)
            val span = dist[i] - dist[i - 1]
            val k = if (span > 0) (d - dist[i - 1]) / span else 0f
            return pts[i - 1][0] + (pts[i][0] - pts[i - 1][0]) * k to pts[i - 1][1] + (pts[i][1] - pts[i - 1][1]) * k
        }

        fun stroke(from: Float, to: Float, width: Float, color: Long) {
            val path = Path()
            val (x, y) = at(from)
            path.moveTo(x, y)
            val a = from * dist.last(); val b = to * dist.last()
            pts.forEachIndexed { i, q -> if (dist[i] > a && dist[i] < b) path.lineTo(q[0], q[1]) }
            val (x2, y2) = at(to)
            path.lineTo(x2, y2)
            line.color = color.toInt(); line.strokeWidth = width
            line.strokeCap = Paint.Cap.BUTT
            c.drawPath(path, line)
        }
    }

    // ---------- shared ----------

    private fun round(b: RectF, rad: Float, color: Long) { fill.color = color.toInt(); c.drawRoundRect(b, rad, rad, fill) }
    private fun grow(r: RectF, by: Float) = RectF(r.left - by, r.top - by, r.right + by, r.bottom + by)

    private enum class Align { LEFT, CENTER, RIGHT }

    /** [weight] and [stretch] are for Archivo, a variable font; Quicksand comes in the one weight used. */
    private fun paint(size: Float, color: Long, face: Typeface, weight: Int = 700, stretch: Int = 100) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        if (face === fonts.archivo) fontVariationSettings = "'wght' $weight, 'wdth' $stretch"
        textSize = size
        this.color = color.toInt()
        isSubpixelText = true
        isLinearText = true // even letter spacing when the canvas is scaled
    }

    /** [max]: the text gets smaller to fit, down to three quarters, then it is cut with "…". */
    private fun text(s: String, x: Float, y: Float, size: Float, color: Long, face: Typeface, weight: Int = 700, stretch: Int = 100, align: Align = Align.LEFT, max: Float = Float.MAX_VALUE) {
        if (s.isEmpty()) return
        val pt = paint(size, color, face, weight, stretch)
        var shown = s
        val full = pt.measureText(s)
        if (full > max) {
            pt.textSize = size * (max / full).coerceAtLeast(.75f)
            while (shown.length > 1 && pt.measureText(shown) > max + .5f) shown = shown.dropLast(if (shown.endsWith("…")) 2 else 1).trimEnd() + "…"
        }
        val tw = pt.measureText(shown)
        c.drawText(shown, when (align) { Align.LEFT -> x; Align.CENTER -> x - tw / 2; Align.RIGHT -> x - tw }, y, pt)
    }

    private companion object {
        const val CORNER = 24f
        const val ON_FIELD = 0xFFFFFFFF
        const val SOFT = 0xEBFFFFFF
        val TOGETHER = Regex("""\d+ × [\d.:]+( (min|s|m|km)\b)?|[\d.]+ (km|min)\b""")
    }
}
