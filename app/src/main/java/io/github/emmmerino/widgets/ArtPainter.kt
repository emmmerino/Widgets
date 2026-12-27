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
            is Art.Week -> week(art)
            is Art.Menu -> places = MenuPainter(c, fonts, p, night, w, h).draw(art, LocalDate.now())
        }
        if (tag != null) {
            val tw = paint(9.5f, 0, fonts.quicksand).measureText(tag) + 14f
            round(RectF((w - tw) / 2, 2f, (w + tw) / 2, 16f), 7f, p.ink)
            text(tag, w / 2, 12.3f, 9.5f, p.surface, fonts.quicksand, align = Align.CENTER)
        }
        return bmp
    }

    // ---------- Run Log: the last seven days on the infield, the week's goals as lanes round them ----------

    private fun week(a: Art.Week) {
        round(RectF(0f, 0f, w, h), CORNER, a.field.of(night))
        if (h < 100f) return weekRow(a)
        val m = 8f
        // A tall widget has the goals under the track instead of inside it.
        val under = if (h >= 300f) 44f else 0f
        val th = if (under > 0f) min(h - 2 * m - under, (w - 2 * m) * .8f) else h - 2 * m
        val top = (h - th - under) / 2
        val inside = lanes(a, RectF(m, top, w - m, top + th), (th * .042f).coerceIn(5f, 9f))
        if (under > 0f) {
            val widths = a.goals.map { 25f + goalWidth(it, 17f) }
            val gap = (w - 36f - widths.sum()) / (a.goals.size - 1).coerceAtLeast(1)
            var x = 18f
            a.goals.forEachIndexed { i, g -> goal(a, i, g, x, top + th + under / 2 + 4f, 17f); x += widths[i] + gap }
        }
        val pad = 5f + inside.radius * .22f
        val b = RectF(inside.r.left + pad, inside.r.top + pad * .65f, inside.r.right - pad, inside.r.bottom - pad * .5f)
        if (b.width() < 140f) weekSquare(a, b) else weekWide(a, b, goals = under == 0f && b.width() >= 210f)
    }

    /** The kilometres and what's next, the goals beside them, and a tile per day. */
    private fun weekWide(a: Art.Week, b: RectF, goals: Boolean) {
        val tile = min((b.width() - 6 * 5f) / 7, b.height() * .31f)
        val labels = 13f
        val free = b.height() - tile - labels
        // With room to spare, what's next gets the whole width under the goals.
        val below = if (goals && free >= 86f && a.next != null) 22f else 0f
        val head = free - below
        val step = min(23f, (head - 4f) / a.goals.size.coerceAtLeast(1))
        val said = min(14f, step * .82f)
        val beside = if (goals) a.goals.maxOfOrNull { 25f + goalWidth(it, said) } ?: 0f else 0f
        val room = b.width() - if (goals) beside + 12f else 0f
        val lines = listOfNotNull(a.label, if (goals) null else a.goals.firstOrNull()?.takeIf { h < 300f }?.let { said(it) }, a.next.takeIf { below == 0f }).take(if (head >= 54f) 3 else 1)
        val small = (head * .17f).coerceIn(11f, 14f)
        val lead = small * 1.4f
        val size = min(head - lines.size * lead - 6f, 46f).coerceAtLeast(20f)
        val block = size * .74f + lines.size * lead
        var y = b.top + (head - 8f - block).coerceAtLeast(0f) / 2 + size * .74f
        number(a, b.left, y, size, room)
        lines.forEachIndexed { i, l -> text(l, b.left, y + (i + 1) * lead, small, SOFT, fonts.archivo, 540, max = room) }
        if (below > 0f) text(a.next.orEmpty(), b.left, b.top + free - 14f, small, SOFT, fonts.archivo, 540, max = b.width())
        if (goals) {
            y = b.top + (head - 8f) / 2
            a.goals.forEachIndexed { i, g -> goal(a, i, g, b.right - beside, y + (i - (a.goals.size - 1) / 2f) * step, said, min(18f, step - 3f)) }
        }
        days(a, b.left, b.right, b.bottom - labels - tile / 2, tile, labels = true)
    }

    /** Two cells wide: the kilometres, the training load and the days as dots. */
    private fun weekSquare(a: Art.Week, b: RectF) {
        val size = 25f
        val y = b.centerY() - 8f
        val nw = numberWidth(a, size)
        number(a, b.centerX() - min(nw, b.width()) / 2, y, size, b.width())
        a.goals.firstOrNull()?.let { text(said(it), b.centerX(), y + 16f, 11.5f, SOFT, fonts.archivo, 540, align = Align.CENTER, max = b.width()) }
        days(a, b.left, b.right, y + 31f, min(12f, (b.width() - 6 * 3f) / 7), labels = false, gap = 3f)
    }

    /** One row high: no room for the track. */
    private fun weekRow(a: Art.Week) {
        val load = a.goals.firstOrNull()?.let { said(it) }.orEmpty()
        val x = 18f
        if (w < 240f) {
            val room = w - 2 * x
            number(a, x, h / 2 - 5f, 21f, room)
            text(load, x, h / 2 + 9f, 11.5f, SOFT, fonts.archivo, 540, max = room)
            days(a, x, x + min(room, 96f), h / 2 + 21f, 10f, labels = false, gap = 4f)
            return
        }
        val left = maxOf(numberWidth(a, 25f), paint(12.5f, 0, fonts.archivo, 540).measureText(load))
        number(a, x, h / 2 + 1f, 25f, left)
        text(load, x, h / 2 + 19f, 12.5f, SOFT, fonts.archivo, 540)
        days(a, x + left + 16f, w - x + 2f, h / 2 - 7f, 32f, labels = true)
    }

    private fun numberWidth(a: Art.Week, size: Float) =
        paint(size, 0, fonts.archivo, 740, 106).measureText(a.text) + size * .16f + paint(size * .5f, 0, fonts.archivo, 600).measureText(a.unit)

    private fun number(a: Art.Week, x: Float, y: Float, size: Float, max: Float) {
        val fits = size * min(1f, max / numberWidth(a, size))
        text(a.text, x, y, fits, ON_FIELD, fonts.archivo, 740, 106)
        text(a.unit, x + paint(fits, 0, fonts.archivo, 740, 106).measureText(a.text) + fits * .16f, y, fits * .5f, SOFT, fonts.archivo, 600)
    }

    /** A tile per day, white with the workout type's colour when you trained. The last one is today. */
    private fun days(a: Art.Week, left: Float, right: Float, cy: Float, largest: Float, labels: Boolean, gap: Float = 5f) {
        val n = a.days.size
        if (n == 0) return
        val s = min(largest, (right - left - gap * (n - 1)) / n)
        val step = if (labels && n > 1) (right - left - s) / (n - 1) else s + gap
        val from = if (labels) left else (left + right - (s * n + gap * (n - 1))) / 2
        a.days.forEachIndexed { i, d ->
            val b = RectF(from + i * step, cy - s / 2, from + i * step + s, cy + s / 2)
            val rad = s * .27f
            val today = i == n - 1
            round(b, rad, if (d.color != null) ON_FIELD else a.lane.of(night))
            if (d.color != null && s < 16f) round(grow(b, -s * .2f), rad * .7f, d.color)
            else if (d.color != null) {
                c.save(); c.clipPath(Path().apply { addRoundRect(b, rad, rad, Path.Direction.CW) })
                fill.color = d.color.toInt(); c.drawRect(b.left, b.bottom - s * .13f, b.right, b.bottom, fill)
                c.restore()
                val mark = d.ski || d.strength
                if (d.text != null) text(d.text, b.centerX(), cy + s * if (mark) .06f else .13f, s * .46f, d.color, fonts.archivo, 740, align = Align.CENTER, max = s * .84f)
                val my = if (d.text != null) cy + s * .2f else cy - s * .04f
                val len = s * if (d.ski && d.strength) .3f else if (d.text != null) .4f else .56f
                if (d.ski) skis(b.centerX() - if (d.strength) s * .22f else 0f, my, len, d.color)
                if (d.strength) barbell(b.centerX() + if (d.ski) s * .22f else 0f, my, len, d.color)
            }
            if (today) { line.strokeWidth = if (s < 16f) 1.2f else 1.6f; line.color = ON_FIELD.toInt(); val o = grow(b, if (s < 16f) 1.5f else 2.4f); c.drawRoundRect(o, rad + 2f, rad + 2f, line) }
            if (labels) text(d.label, b.centerX(), b.bottom + 13f, 10.5f, if (today) ON_FIELD else SOFT, fonts.archivo, if (today) 760 else 540, align = Align.CENTER)
        }
    }

    /** A pair of skis seen from the side, tips turned up to the right. */
    private fun skis(cx: Float, cy: Float, len: Float, color: Long) {
        line.color = color.toInt(); line.strokeWidth = len * .1f; line.strokeCap = Paint.Cap.ROUND
        for (i in 0..1) {
            val x = cx - len / 2 - len * .05f + i * len * .1f; val y = cy + (i - .5f) * len * .24f
            c.drawPath(Path().apply { moveTo(x, y); lineTo(x + len * .78f, y); quadTo(x + len * .93f, y, x + len, y - len * .15f) }, line)
        }
        line.strokeCap = Paint.Cap.BUTT
    }

    /** The app's strength icon. */
    private fun barbell(cx: Float, cy: Float, len: Float, color: Long) {
        line.color = color.toInt(); line.strokeWidth = len * .12f; line.strokeCap = Paint.Cap.ROUND
        c.drawLine(cx - len * .3f, cy, cx + len * .3f, cy, line)
        for (side in listOf(-1, 1)) {
            c.drawLine(cx + side * len * .3f, cy - len * .28f, cx + side * len * .3f, cy + len * .28f, line)
            c.drawLine(cx + side * len * .5f, cy - len * .16f, cx + side * len * .5f, cy + len * .16f, line)
        }
        line.strokeCap = Paint.Cap.BUTT
    }

    /** Draws a lane per goal in [r], filled as far as it has come, and returns what's inside them. */
    private fun lanes(a: Art.Week, r: RectF, lane: Float): Lap {
        val gap = lane * .25f
        val n = a.goals.size
        val outer = min(r.height() * .36f, 84f)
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

    private fun said(g: Art.Goal) = "${g.now}/${g.want} ${g.unit}"

    private fun goalWidth(g: Art.Goal, size: Float) =
        paint(size, 0, fonts.archivo, 720, 108).measureText("${g.now}") + paint(size * .69f, 0, fonts.archivo, 540).measureText("/${g.want} ${g.unit}")

    /** The lane's number on a tile, white once the goal is reached, and how far it has come: "110/305 TSS". */
    private fun goal(a: Art.Week, i: Int, g: Art.Goal, x: Float, cy: Float, size: Float, tile: Float = 18f) {
        round(RectF(x + 18f - tile, cy - tile / 2, x + 18f, cy + tile / 2), tile * .3f, if (g.done) ON_FIELD else a.lane.of(night))
        text("${i + 1}", x + 18f - tile / 2, cy + tile * .22f, tile * .61f, if (g.done) a.field.of(night) else ON_FIELD, fonts.archivo, 700, align = Align.CENTER)
        text("${g.now}", x + 25f, cy + size * .35f, size, ON_FIELD, fonts.archivo, 720, 108)
        text("/${g.want} ${g.unit}", x + 25f + paint(size, 0, fonts.archivo, 720, 108).measureText("${g.now}"), cy + size * .35f, size * .69f, SOFT, fonts.archivo, 540)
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
    }
}
