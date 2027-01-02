package io.github.emmmerino.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The sites' fonts: Archivo (Run Log), Bricolage Grotesque and Figtree (Köksplanen), Quicksand (the example tag),
 *  Sora and Inter (Run Log's Night glass look). */
class ArtFonts(val archivo: Typeface, val figtree: Typeface, val quicksand: Typeface, val bricolage: Typeface, val sora: Typeface? = null, val inter: Typeface? = null)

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
            val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.quicksand; textSize = 9.5f; color = p.surface.toInt(); isSubpixelText = true }
            val tw = pt.measureText(tag) + 14f
            round(RectF((w - tw) / 2, 2f, (w + tw) / 2, 16f), 7f, p.ink)
            c.drawText(tag, (w - tw) / 2 + 7f, 12.3f, pt)
        }
        return bmp
    }

    // ---------- Run Log: the last seven days on the infield, the week's goals as lanes round them ----------

    /** Night glass: navy glass, lanes that glow, see-through tiles, Sora numbers. */
    private var glass = false

    private fun week(a: Art.Week) {
        glass = a.glass && fonts.sora != null && fonts.inter != null
        if (glass) glassCard() else round(RectF(0f, 0f, w, h), CORNER, p.surface)
        val oneRow = h < 100f
        val b = track(a, RectF(0f, 0f, w, h).let { grow(it, if (oneRow) -5f else -8f) }, if (oneRow) 4f else (h * .038f).coerceIn(5.7f, 10f))
        when {
            oneRow -> weekRow(a, b)
            w < 200f -> weekSquare(a, b)
            else -> weekField(a, b)
        }
    }

    /** The infield and a lane per goal round it, the first goal on the inside. Returns the infield. */
    private fun track(a: Art.Week, r: RectF, lane: Float): RectF {
        val gap = lane * .2f
        val n = a.goals.size
        val deep = n * lane + (n - 1) * gap
        val outer = min(r.height() * .37f, 78f)
        val inside = grow(r, -deep)
        round(grow(r, gap - deep), (outer - deep + gap).coerceAtLeast(4f), if (glass) alpha(GLASS_LIGHT, .05f) else p.bg)
        if (glass) { line.strokeWidth = .7f; line.color = alpha(GLASS_LIGHT, .12f).toInt(); val b = grow(r, gap - deep); val rad = (outer - deep + gap).coerceAtLeast(4f); c.drawRoundRect(b, rad, rad, line) }
        val laps = a.goals.mapIndexed { i, g ->
            val d = lane / 2 + (n - 1 - i) * (lane + gap)
            Lap(grow(r, -d), outer - d).also { lap ->
                val color = g.color.of(night)
                lap.stroke(0f, 1f, lane, if (glass) alpha(color, .16f) else mix(color, p.surface, .17f))
                // A soft glow under the part that is done.
                if (glass && g.share > .01f) { lap.stroke(0f, g.share, lane * 1.6f, alpha(color, .16f)); lap.stroke(0f, g.share, lane, alpha(color, .28f)) }
                // Brighter towards the runner.
                val steps = (g.share * 90).toInt().coerceAtLeast(6)
                if (g.share > .01f) for (k in 0 until steps)
                    lap.stroke(g.share * k / steps, g.share * min(k + 1.15f, steps.toFloat()) / steps, lane * .62f, mix(color, p.surface, .45f + .55f * (k + 1) / steps))
            }
        }
        finish(r.right - outer, r.bottom - deep, deep)
        a.goals.forEachIndexed { i, g ->
            if (g.share > .01f && !g.done) {
                val (x, y) = laps[i].at(g.share)
                if (glass) { circle(x, y, lane * 1.25f, alpha(g.color.of(night), .22f)); circle(x, y, lane * .62f, p.ink) }
                else { circle(x, y, lane * .74f, p.surface); circle(x, y, lane * .5f, g.color.of(night)) }
            }
        }
        return inside
    }

    /** The finish line: a chequered strip across the lanes where the home straight ends. */
    private fun finish(x: Float, top: Float, deep: Float) {
        val rows = 8
        val s = deep / rows
        for (i in 0 until rows) for (j in 0..1) {
            fill.color = (if ((i + j) % 2 == 0) (if (glass) alpha(p.ink, .8f) else p.ink) else if (glass) alpha(p.ink, .08f) else p.surface).toInt()
            c.drawRect(x - s + j * s, top + i * s, x + j * s, top + (i + 1) * s, fill)
        }
    }

    /** What the seven days cover and the smaller goals, the distance and the load against its goal, and a tile per day. */
    private fun weekField(a: Art.Week, b: RectF) {
        val load = a.goals.firstOrNull()
        val rest = a.goals.drop(1)
        // The measures are for k = 1, a large widget; a lower one leaves the top line out.
        val top = b.height() >= 105f
        val k = min(b.height() * .87f / if (top) 121f else 100f, b.width() / 262f).coerceIn(.76f, 1.35f)
        val next = a.next?.takeIf { b.height() >= 150f }
        val l = b.left + 13f * k; val right = b.right - 13f * k
        val headH = if (top) 21f * k else 0f
        val size = 42f * k
        val cap = 11.5f * k.coerceAtLeast(.9f)
        val capH = 16f * k
        val nextH = if (next != null) 20f * k else 0f
        val tile = min((right - l - 6 * 6f * k) / 7, 33f * k)
        val rows = headH + size * .7f + capH + nextH + 9f * k + tile + 13f * k
        val air = ((b.height() - rows) * .12f - 4f).coerceIn(0f, 24f) // between the groups on a tall widget
        val total = rows + air * if (next != null) 2 else 1
        var y = b.centerY() - total / 2
        if (top) {
            val turn = 5f * k // the corners are round
            var x = right - turn
            for (g in rest.reversed()) { x -= wide(said(g), cap, 600); text(said(g), x, y + 10f * k, cap, g.color.of(night), 600); x -= 9f * k }
            text(a.label.orEmpty(), l + turn, y + 10f * k, cap, p.muted, 560, max = x - l - turn)
            y += headH
        }
        y += size * .7f
        val share = load?.let { "${if (it.want > 0) Math.round(it.now * 100f / it.want) else 100}%" }.orEmpty()
        val fits = size * min(1f, (right - l - 12f * k) / (numberWidth(a, size) + wide(share, size, 660, NARROW)))
        number(a, l, y, fits)
        if (load != null) {
            text(share, right, y, fits, load.color.of(night), 660, NARROW, Align.RIGHT)
            val others = if (top) 0f else rest.map { wide(said(it), cap, 600) + 8f }.sum()
            val of = "of ${load.want} ${load.unit}".let { if (others + wide(it, cap, 520) > right - l) "of ${load.want}" else it }
            text(of, right, y + capH - 1f, cap, p.muted, 520, align = Align.RIGHT)
            val room = right - l - wide(of, cap, 520) - 10f
            if (top) text(listOfNotNull("${load.now} ${load.unit}", a.ski).joinToString(" · "), l, y + capH - 1f, cap, p.muted, 520, max = room)
            else {
                var x = l
                for (g in rest) { text(said(g), x, y + capH - 1f, cap, g.color.of(night), 600); x += wide(said(g), cap, 600) + 8f }
            }
        }
        y += capH + air
        // Asking for the run's effort: in the first lane's colour, so it reads as something to tap.
        val nextInk = if (a.ask != null) load?.color?.of(night) ?: p.ink else p.ink
        if (next != null) { text(next, l, y + 14f * k, cap, nextInk, if (a.ask != null) 620 else 560, max = right - l); y += nextH + air }
        days(a, l, right, y + 9f * k + tile / 2, tile, labels = true, size = 10f * k.coerceAtLeast(.95f))
    }

    /** Two cells wide: everything centred. */
    private fun weekSquare(a: Art.Week, b: RectF) {
        val inner = grow(b, -7f)
        val size = 33f
        val y = b.centerY() - 4f
        val fits = size * min(1f, inner.width() / numberWidth(a, size))
        number(a, b.centerX() - numberWidth(a, fits) / 2, y, fits)
        a.goals.firstOrNull()?.let { text(said(it), b.centerX(), y + 15f, 11.5f, it.color.of(night), 600, align = Align.CENTER, max = inner.width()) }
        days(a, inner.left, inner.right, y + 30f, (inner.width() - 6 * 3f) / 7, labels = false)
    }

    /** One row high: the distance, and the days when there is room. */
    private fun weekRow(a: Art.Week, b: RectF) {
        val size = min(30f, b.height() * .8f)
        val base = b.centerY() + size * .35f
        if (w < 240f) return number(a, b.centerX() - numberWidth(a, size) / 2, base, size)
        val x = b.left + 14f
        number(a, x, base, size)
        days(a, x + numberWidth(a, size) + 18f, b.right - 12f, b.centerY(), 24f, labels = false)
    }

    private fun said(g: Art.Goal) = "${g.now}/${g.want} ${g.unit}"

    private fun numberWidth(a: Art.Week, size: Float) = wide(a.text, size, 660, NARROW) + size * .09f + wide(a.unit, size * .42f, 560)

    private fun number(a: Art.Week, x: Float, y: Float, size: Float) {
        text(a.text, x, y, size, p.ink, 660, NARROW)
        text(a.unit, x + wide(a.text, size, 660, NARROW) + size * .09f, y, size * .42f, p.muted, 560)
    }

    /** A tile per day in the workout type's colour, with its km. The last one is today. */
    private fun days(a: Art.Week, left: Float, right: Float, cy: Float, largest: Float, labels: Boolean, size: Float = 10f) {
        val n = a.days.size
        if (n == 0) return
        val s = min(largest, (right - left) / n - 2f)
        val step = (right - left - s) / (n - 1).coerceAtLeast(1)
        a.days.forEachIndexed { i, d ->
            val b = RectF(left + step * i, cy - s / 2, left + step * i + s, cy + s / 2)
            val rad = s * .26f
            val today = i == n - 1
            val color = d.color?.of(night)
            if (glass) glassTile(b, rad, color)
            if (color == null) { if (!glass) round(b, rad, p.sunk) }
            else if (glass) {
                if (s >= 16f) {
                    val mark = d.ski || d.strength
                    if (d.text != null) text(d.text, b.centerX(), cy + s * if (mark) .05f else .15f, s * .5f, p.ink, 600, 78, Align.CENTER, s * .84f)
                    val my = if (d.text != null) cy + s * .22f else cy - s * .04f
                    val len = s * if (d.ski && d.strength) .32f else if (d.text != null) .46f else .56f
                    if (d.ski) skis(b.centerX() - if (d.strength) s * .22f else 0f, my, len)
                    if (d.strength) barbell(b.centerX() + if (d.ski) s * .22f else 0f, my, len)
                }
            } else {
                round(b, rad, color)
                if (s >= 16f) {
                    c.save(); c.clipRect(b.left, b.top, b.right, b.bottom - s * .1f)
                    round(b, rad, mix(color, p.surface, .26f))
                    c.restore()
                    val mark = d.ski || d.strength
                    if (d.text != null) text(d.text, b.centerX(), cy + s * if (mark) .05f else .15f, s * .5f, p.ink, 660, 78, Align.CENTER, s * .84f)
                    val my = if (d.text != null) cy + s * .22f else cy - s * .04f
                    val len = s * if (d.ski && d.strength) .32f else if (d.text != null) .46f else .56f
                    if (d.ski) skis(b.centerX() - if (d.strength) s * .22f else 0f, my, len)
                    if (d.strength) barbell(b.centerX() + if (d.ski) s * .22f else 0f, my, len)
                }
            }
            val accent = a.goals.firstOrNull()?.color?.of(night) ?: p.accent
            if (today) {
                if (glass) { line.strokeWidth = 3f; line.color = alpha(accent, .25f).toInt(); c.drawRoundRect(grow(b, 1f), rad + 1f, rad + 1f, line) }
                line.strokeWidth = if (glass) 1.2f else 1.5f; line.color = accent.toInt(); c.drawRoundRect(b, rad, rad, line)
            }
            if (labels) text(d.label, b.centerX(), b.bottom + size * 1.25f, size, if (today) accent else p.muted, if (today) 720 else 520, align = Align.CENTER)
        }
    }

    /** A pair of skis seen from the side, tips turned up to the right. */
    private fun skis(cx: Float, cy: Float, len: Float) {
        line.color = p.ink.toInt(); line.strokeWidth = len * .085f; line.strokeCap = Paint.Cap.ROUND
        for (i in 0..1) {
            val x = cx - len / 2 - len * .05f + i * len * .1f; val y = cy + (i - .5f) * len * .22f
            c.drawPath(Path().apply { moveTo(x, y); lineTo(x + len * .78f, y); quadTo(x + len * .93f, y, x + len, y - len * .15f) }, line)
        }
        line.strokeCap = Paint.Cap.BUTT
    }

    /** The app's strength icon. */
    private fun barbell(cx: Float, cy: Float, len: Float) {
        line.color = p.ink.toInt(); line.strokeWidth = len * .1f; line.strokeCap = Paint.Cap.ROUND
        c.drawLine(cx - len * .3f, cy, cx + len * .3f, cy, line)
        for (side in listOf(-1, 1)) {
            c.drawLine(cx + side * len * .3f, cy - len * .28f, cx + side * len * .3f, cy + len * .28f, line)
            c.drawLine(cx + side * len * .5f, cy - len * .16f, cx + side * len * .5f, cy + len * .16f, line)
        }
        line.strokeCap = Paint.Cap.BUTT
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

    // ---------- Night glass ----------

    /** The card: navy from top to bottom, a blue glow at the top and a violet one low on the right, a thin light edge. */
    private fun glassCard() {
        val r = RectF(0f, 0f, w, h)
        fill.shader = LinearGradient(0f, 0f, 0f, h, p.bg2.toInt(), p.bg.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, CORNER, CORNER, fill)
        fill.shader = RadialGradient(w * .5f, -h * .1f, maxOf(w, h) * .8f, alpha(0xFF2A3FA8, .55f).toInt(), 0, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, CORNER, CORNER, fill)
        fill.shader = RadialGradient(w * .95f, h * 1.05f, maxOf(w, h) * .55f, alpha(GLASS_VIOLET, .28f).toInt(), 0, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, CORNER, CORNER, fill)
        fill.shader = null
        line.strokeWidth = 1f; line.color = alpha(GLASS_LIGHT, .16f).toInt()
        c.drawRoundRect(grow(r, -.5f), CORNER - .5f, CORNER - .5f, line)
    }

    /** A see-through tile: the colour faintly, lighter at the top, a fine edge. Empty days are clear glass. */
    private fun glassTile(b: RectF, rad: Float, color: Long?) {
        fill.shader = LinearGradient(0f, b.top, 0f, b.bottom,
            alpha(color ?: GLASS_LIGHT, if (color == null) .09f else .42f).toInt(), alpha(color ?: GLASS_LIGHT, if (color == null) .03f else .18f).toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(b, rad, rad, fill)
        fill.shader = null
        line.strokeWidth = .8f; line.color = alpha(color ?: GLASS_LIGHT, if (color == null) .14f else .7f).toInt()
        c.drawRoundRect(grow(b, -.4f), rad, rad, line)
    }

    // ---------- shared ----------

    private fun round(b: RectF, rad: Float, color: Long) { fill.color = color.toInt(); c.drawRoundRect(b, rad, rad, fill) }
    private fun circle(x: Float, y: Float, r: Float, color: Long) { fill.color = color.toInt(); c.drawCircle(x, y, r, fill) }
    private fun grow(r: RectF, by: Float) = RectF(r.left - by, r.top - by, r.right + by, r.bottom + by)

    private enum class Align { LEFT, CENTER, RIGHT }

    /** Archivo is a variable font: [weight], and [stretch] for narrower or wider letters. In Night glass the big
     *  numbers are light Sora and the rest Inter. */
    private fun paint(size: Float, color: Long, weight: Int, stretch: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = if (!glass) fonts.archivo else if (stretch == NARROW) fonts.sora else fonts.inter
        fontVariationSettings = if (!glass) "'wght' $weight, 'wdth' $stretch" else if (stretch == NARROW) "'wght' 300" else "'wght' ${weight - 90}"
        if (glass && stretch == NARROW) letterSpacing = -.03f
        textSize = size
        this.color = color.toInt()
        isSubpixelText = true
        isLinearText = true // even letter spacing when the canvas is scaled
    }

    private fun wide(s: String, size: Float, weight: Int, stretch: Int = 100) = paint(size, 0, weight, stretch).measureText(s)

    /** [max]: the text gets smaller to fit, down to three quarters, then it is cut with "…". */
    private fun text(s: String, x: Float, y: Float, size: Float, color: Long, weight: Int, stretch: Int = 100, align: Align = Align.LEFT, max: Float = Float.MAX_VALUE) {
        if (s.isEmpty()) return
        val pt = paint(size, color, weight, stretch)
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
        const val NARROW = 68 // the big numbers
        const val GLASS_LIGHT = 0xFFBED2FF
        const val GLASS_VIOLET = 0xFF7D6BFF

        fun alpha(c: Long, a: Float): Long = (c and 0xFFFFFF) or ((a * 255).toLong().coerceIn(0, 255) shl 24)

        fun mix(a: Long, b: Long, share: Float): Long {
            fun ch(s: Int) = ((((a shr s) and 0xFF) * share + ((b shr s) and 0xFF) * (1 - share)).toLong().coerceIn(0, 255)) shl s
            return 0xFF000000 or ch(16) or ch(8) or ch(0)
        }
    }
}
