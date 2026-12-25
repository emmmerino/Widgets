package io.github.emmmerino.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The sites' fonts: Barlow Condensed (Run Log's numbers), Figtree (its text), Quicksand (the example tag), Bricolage Grotesque (Köksplanen). */
class ArtFonts(val barlow: Typeface, val figtree: Typeface, val quicksand: Typeface, val bricolage: Typeface)

/**
 * Draws an [Art] for one widget size and one mode (light or dark). All measures are in dp; the canvas
 * is scaled to pixels. [note] is the sync time; [example]: the data is made up, and note says so on a tag at the top.
 */
class ArtPainter(private val fonts: ArtFonts, private val p: Palette, private val night: Boolean, private val w: Float, private val h: Float, private val note: String?, private val example: Boolean = false) {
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
            is Art.Track -> track(art)
            is Art.Menu -> places = MenuPainter(c, fonts, p, night, w, h).draw(art, LocalDate.now())
        }
        if (example && note != null) {
            val tw = width(note, 9.5f, fonts.quicksand) + 14f
            round(RectF((w - tw) / 2, 2f, (w + tw) / 2, 16f), 7f, p.ink)
            text(note, w / 2, 12.3f, 9.5f, p.surface, fonts.quicksand, 700, Align.CENTER)
        }
        return bmp
    }

    // ---------- Run Log: the track ----------

    private fun track(a: Art.Track) {
        card(p.surface, p.surface)
        val oneRow = h < 100
        val inset = if (oneRow) 6f else 9f
        val lane = if (oneRow) 10f else if (h >= 200) 20f else 16f
        val r = RectF(inset + lane / 2, inset + lane / 2, w - inset - lane / 2, h - inset - lane / 2)
        val radius = min(min(r.width(), r.height()) / 2, if (oneRow) 99f else if (h >= 200) 64f else 54f)
        val lap = Lap(r, radius)

        // The infield, the track and its lane lines.
        val inner = RectF(r.left + lane / 2, r.top + lane / 2, r.right - lane / 2, r.bottom - lane / 2)
        round(inner, radius - lane / 2, p.bg)
        lap.stroke(0f, 1f, lane, p.accentSoft)
        for (o in if (oneRow) listOf(0f) else listOf(-lane / 6, lane / 6)) Lap(grow(r, o), radius + o).stroke(0f, 1f, 0.8f, mix(p.accent, p.accentSoft, .28f))

        // One lap is a usual week. The run so far, brighter toward the runner; a second lap goes over the first.
        val ratio = a.ratio?.toFloat() ?: 0f
        if (ratio > 0.005f) {
            val color = if (a.over) p.warn else p.accent
            val part = if (ratio > 1f) min(ratio - 1f, 1f) else ratio
            if (ratio > 1f) lap.stroke(0f, 1f, lane * .5f, mix(color, p.accentSoft, .5f))
            val steps = (part * 90).toInt().coerceAtLeast(6)
            for (i in 0 until steps) {
                val t = (i + 1f) / steps
                lap.stroke(part * i / steps, part * (i + 1.15f).coerceAtMost(steps.toFloat()) / steps, lane * .5f, mix(color, if (ratio > 1f) mix(color, p.accentSoft, .5f) else p.accentSoft, .3f + .7f * t))
            }
            finish(r, radius, lane)
            val (x, y) = lap.at(part)
            circle(x, y, lane * .62f, p.surface)
            circle(x, y, lane * .42f, color)
        } else finish(r, radius, lane)

        if (oneRow) trackRow(a, inner) else trackField(a, inner)
    }

    private fun trackRow(a: Art.Track, r: RectF) {
        val size = min(32f, r.height() * .72f)
        val numW = width(a.text, size, fonts.barlow) + unitWidth(a.unit, 12f)
        val base = r.centerY() + size * .35f
        if (w < 220) { number(a.text, a.unit, r.centerX() - numW / 2, base, size, 12f); return }
        val x = r.left + r.height() / 2
        number(a.text, a.unit, x, base, size, 12f)
        val left = x + numW + 16f
        days(a.days, left, r.right - r.height() / 2 + 4f, r.centerY(), 24f, 4f, labels = false)
    }

    private fun trackField(a: Art.Track, r: RectF) {
        val narrow = w < 200
        val tall = r.height() >= 130 && !narrow
        val padX = if (narrow) 13f else if (tall) 24f else 20f
        val l = r.left + padX; val right = r.right - padX
        val gap = if (narrow) 2.5f else if (tall) 7f else 5f
        val tile = min((right - l - gap * 6) / 7, min(44f, r.height() * .25f))
        val labels = !narrow
        var size = if (tall) min(60f, r.height() * .32f) else if (narrow) 36f else 38f
        // A long week next to its percentage (104.6 km, 142%): both numbers get smaller, so they never meet.
        val unit = unitWidth(a.unit, if (tall) 15f else if (narrow) 12f else 13f)
        val both = width(a.text, size, fonts.barlow) + if (narrow) 0f else 12f + width(a.ratioText.orEmpty(), size, fonts.barlow)
        size *= min(1f, (right - l - unit) / both)

        if (narrow) {
            // Everything centred on the round infield.
            val total = size * .7f + 15f + 9f + tile
            var y = r.centerY() - total / 2 + size * .7f
            val nw = width(a.text, size, fonts.barlow) + unitWidth(a.unit, 12f)
            number(a.text, a.unit, r.centerX() - nw / 2, y, size, 12f)
            y += 14f
            // The lap already shows how the week compares, so the skiing takes the line in a week that has some.
            val under = a.ski ?: a.ratioText?.let { "$it of usual" } ?: a.label.orEmpty()
            text(under, r.centerX(), y, 10f, if (a.ski != null) p.ink else p.muted, fonts.figtree, 600, Align.CENTER, right - l)
            y += 10f
            days(a.days, l, right, y + tile / 2, tile, gap, labels = false)
            return
        }

        val headH = if (tall) 14f else 0f
        val capH = 14f
        val total = headH + (if (tall) 12f else 0f) + size * .7f + capH + (if (tall) 16f else 9f) + tile + 12f
        var y = r.centerY() - total / 2
        if (tall) {
            text(a.label.orEmpty(), l, y + 10f, 12f, p.muted, fonts.figtree, 600)
            note?.takeIf { !example }?.let { text(it, right, y + 10f, 11f, p.muted, fonts.figtree, 500, Align.RIGHT) }
            y += headH + 12f
        }
        y += size * .7f
        number(a.text, a.unit, l, y, size, if (tall) 15f else 13f)
        val ski = if (tall) null else a.ski // tall: "load" has it
        text((ski ?: if (tall) a.load else a.label).orEmpty(), l, y + capH, 11f, if (ski != null) p.ink else p.muted, fonts.figtree, 500)
        if (a.ratioText != null) {
            val color = if (a.over) p.warn else p.accent
            number(a.ratioText, null, right - width(a.ratioText, size, fonts.barlow), y, size, 0f, color)
            text(a.ratioLabel.orEmpty(), right, y + capH, 11f, p.muted, fonts.figtree, 500, Align.RIGHT, (right - l) * .5f)
        }
        y += capH + (if (tall) 16f else 9f)
        days(a.days, l, right, y + tile / 2, tile, gap, labels)
    }

    /** The app's week strip: a tile per day in the workout type's colour, with its km. The last one is today. */
    private fun days(list: List<Art.Day>, left: Float, right: Float, cy: Float, maxTile: Float, gap: Float, labels: Boolean) {
        if (list.isEmpty()) return
        val n = list.size
        val s = min(maxTile, (right - left - gap * (n - 1)) / n)
        val step = (right - left - s) / (n - 1).coerceAtLeast(1)
        list.forEachIndexed { i, d ->
            val x = left + step * i
            val b = RectF(x, cy - s / 2, x + s, cy + s / 2)
            val rad = s * .26f
            val today = i == n - 1
            if (d.color != null) {
                val color = d.color.of(night)
                if (s < 17f) round(b, rad, color)
                else {
                    round(b, rad, color)
                    c.save(); c.clipRect(b.left, b.top, b.right, b.bottom - s * .1f)
                    round(b, rad, mix(color, p.surface, .24f))
                    c.restore()
                    text(d.text.orEmpty(), b.centerX(), cy + s * (if (d.ski) .07f else .15f), s * .5f, p.ink, fonts.barlow, 600, Align.CENTER)
                    if (d.ski) skis(b.centerX(), cy + s * .27f, s * .56f)
                }
            } else round(b, rad, if (today) p.surface else p.sunk)
            if (today) { line.strokeWidth = 1.4f; line.color = p.accent.toInt(); c.drawRoundRect(b, rad, rad, line) }
            if (labels) text(d.label, b.centerX(), b.bottom + 12f, 10f, if (today) p.accent else p.muted, fonts.figtree, if (today) 700 else 500, Align.CENTER)
        }
    }

    /** A pair of skis seen from the side, tips turned up to the right. */
    private fun skis(cx: Float, cy: Float, len: Float) {
        line.color = p.ink.toInt(); line.strokeWidth = len * .075f; line.strokeCap = Paint.Cap.ROUND
        for (i in 0..1) {
            val x = cx - len / 2 - len * .05f + i * len * .1f; val y = cy + i * len * .19f
            c.drawPath(Path().apply { moveTo(x, y); lineTo(x + len * .78f, y); quadTo(x + len * .93f, y, x + len, y - len * .15f) }, line)
        }
        line.strokeCap = Paint.Cap.BUTT
    }

    /** The finish line: a chequered strip across the track where the home straight ends. */
    private fun finish(r: RectF, radius: Float, lane: Float) {
        val x = r.right - radius
        val rows = 4
        val s = lane / rows
        for (i in 0 until rows) for (j in 0..1) {
            fill.color = (if ((i + j) % 2 == 0) p.ink else p.surface).toInt()
            c.drawRect(x - s + j * s, r.bottom - lane / 2 + i * s, x + j * s, r.bottom - lane / 2 + (i + 1) * s, fill)
        }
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

    private fun card(from: Long, to: Long) {
        fill.shader = LinearGradient(0f, 0f, w * .35f, h, from.toInt(), to.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(0f, 0f, w, h), CORNER, CORNER, fill)
        fill.shader = null
    }

    private fun round(b: RectF, rad: Float, color: Long) { fill.color = color.toInt(); c.drawRoundRect(b, rad, rad, fill) }
    private fun circle(x: Float, y: Float, r: Float, color: Long) { fill.color = color.toInt(); c.drawCircle(x, y, r, fill) }
    private fun grow(r: RectF, by: Float) = RectF(r.left - by, r.top - by, r.right + by, r.bottom + by)

    private enum class Align { LEFT, CENTER, RIGHT }

    private fun paint(size: Float, color: Long, face: Typeface, weight: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        // Figtree is a variable font; the others come in the one weight the sites use.
        if (face === fonts.figtree) fontVariationSettings = "'wght' $weight"
        textSize = size
        this.color = color.toInt()
        isSubpixelText = true
    }

    private fun width(s: String, size: Float, face: Typeface) = paint(size, 0, face, 500).measureText(s)
    private fun unitWidth(unit: String?, size: Float) = if (unit.isNullOrBlank()) 0f else 3f + paint(size, 0, fonts.figtree, 600).measureText(unit)

    /** [max]: the text gets smaller to fit, down to three quarters, then it is cut with "…". */
    private fun text(s: String, x: Float, y: Float, size: Float, color: Long, face: Typeface, weight: Int = 700, align: Align = Align.LEFT, max: Float = Float.MAX_VALUE) {
        if (s.isEmpty()) return
        val pt = paint(size, color, face, weight)
        var shown = s
        val full = pt.measureText(s)
        if (full > max) {
            pt.textSize = size * (max / full).coerceAtLeast(.75f)
            while (shown.length > 1 && pt.measureText(shown) > max) shown = shown.dropLast(if (shown.endsWith("…")) 2 else 1).trimEnd() + "…"
        }
        val tw = pt.measureText(shown)
        c.drawText(shown, when (align) { Align.LEFT -> x; Align.CENTER -> x - tw / 2; Align.RIGHT -> x - tw }, y, pt)
    }

    /** Run Log's big number in Barlow Condensed with its unit after it. */
    private fun number(s: String, unit: String?, x: Float, y: Float, size: Float, unitSize: Float, color: Long = p.ink) {
        text(s, x, y, size, color, fonts.barlow)
        if (!unit.isNullOrBlank()) text(unit, x + width(s, size, fonts.barlow) + 3f, y, unitSize, p.muted, fonts.figtree, 600)
    }

    private companion object {
        const val CORNER = 24f

        fun mix(a: Long, b: Long, share: Float): Long {
            fun ch(s: Int) = ((((a shr s) and 0xFF) * share + ((b shr s) and 0xFF) * (1 - share)).toLong().coerceIn(0, 255)) shl s
            return 0xFF000000 or ch(16) or ch(8) or ch(0)
        }
    }
}
