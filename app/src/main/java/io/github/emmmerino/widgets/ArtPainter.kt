package io.github.emmmerino.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The sites' fonts: Barlow Condensed (Run Log's numbers), Figtree (its text), Quicksand (På håret). */
class ArtFonts(val barlow: Typeface, val figtree: Typeface, val quicksand: Typeface)

/**
 * Draws an [Art] for one widget size and one mode (light or dark). All measures are in dp; the canvas
 * is scaled to pixels. [note] is the sync time; [example]: the data is made up, and note says so on a tag at the top.
 */
class ArtPainter(private val fonts: ArtFonts, private val p: Palette, private val night: Boolean, private val w: Float, private val h: Float, private val note: String?, private val example: Boolean = false) {
    private lateinit var c: Canvas
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    fun draw(art: Art, scale: Float): Bitmap {
        val bmp = Bitmap.createBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        c = Canvas(bmp)
        c.scale(scale, scale)
        when (art) {
            is Art.Track -> track(art)
            is Art.Tiles -> tiles(art)
            is Art.Podium -> podium(art)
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

    // ---------- På håret: today's blocks ----------

    private fun tiles(a: Art.Tiles) {
        card(p.bg, p.bg2)
        val n = a.tiles.size
        if (h < 100) {
            // One row: the games if they fit, else how many are left, and the fire.
            val fire = a.streak?.let { fireWidth(it, 30f) } ?: 0f
            if (w < 220) {
                val tw = width(a.text, 32f, fonts.quicksand)
                val x = (w - tw - 14f - fire) / 2
                text(a.text, x, h / 2 + 6f, 32f, p.ink, fonts.quicksand)
                text(a.label.substringBefore(" "), x + tw / 2, h / 2 + 20f, 10f, p.muted, fonts.quicksand, 700, Align.CENTER)
                a.streak?.let { fire(it, x + tw + 14f, h / 2, 30f) }
                return
            }
            val right = w - 16f - fire - (if (fire > 0) 12f else 0f)
            blocks(a.tiles, n, RectF(16f, 0f, right, h), 42f, titles = false)
            a.streak?.let { fire(it, w - 16f - fire, h / 2, 30f) }
            return
        }

        val narrow = w < 200
        val pad = if (narrow) 14f else 18f
        val big = if (h >= 200) 40f else 34f
        val top = pad + big * .72f
        val chipH = if (h >= 200) 38f else 32f
        // The text gets smaller if it would run into the fire on a narrow widget ("Klart").
        val free = w - pad * 2 - 8f - (a.streak?.let { fireWidth(it, chipH * .66f) + 18f } ?: 0f)
        val size = big * min(1f, free / width(a.text, big, fonts.quicksand))
        text(a.text, pad, top, size, p.ink, fonts.quicksand)
        val tw = width(a.text, size, fonts.quicksand)
        // On the right: the streak's fire and the week's place, each on its own white block.
        var x = w - pad
        val chipY = top - big * .36f - chipH / 2
        a.streak?.let { s ->
            val cw = fireWidth(s, chipH * .66f) + 18f
            x -= cw
            block(RectF(x, chipY, x + cw, chipY + chipH), 11f, p.surface, edge())
            fire(s, x + 9f, chipY + chipH / 2, chipH * .66f)
            x -= 8f
        }
        if (w >= 230) a.place?.takeIf { it.n > 0 }?.let { pl ->
            val cw = 26f + width(pl.label, 12f, fonts.quicksand) + 20f
            if (x - cw > pad + tw + 56f) {
                x -= cw
                block(RectF(x, chipY, x + cw, chipY + chipH), 11f, p.surface, edge())
                medal(pl, x + 21f, chipY + chipH / 2, 12f)
                text(pl.label, x + 38f, chipY + chipH / 2 + 4.3f, 12f, p.ink, fonts.quicksand)
                x -= 8f
            }
        }
        val room = x - pad - tw - 8f
        if (width(a.label, 13f, fonts.quicksand) <= room) {
            text(a.label, pad + tw + 7f, top - 1f, 13f, p.muted, fonts.quicksand)
        } else if (room >= 24f) {
            // Two short lines beside the number ("spel / kvar").
            val words = a.label.split(" ")
            words.take(2).forEachIndexed { i, s -> text(s, pad + tw + 5f, top - 13f + i * 12f, 11f, p.muted, fonts.quicksand, 700, Align.LEFT, room) }
        }

        val area = RectF(pad, top + (if (narrow) 10f else 14f), w - pad, h - pad + (if (h >= 200) -7f else 2f))
        val titles = area.height() >= 116 && w >= 230
        val cols = when {
            titles -> if (n <= 4) n else (n + 1) / 2
            narrow -> if (n <= 3) n else if (n <= 6) 3 else 4
            else -> n
        }
        blocks(a.tiles, cols, area, if (titles) 58f else 50f, titles)
        if (h >= 200) note?.let { if (!narrow && !example) text(it, w - pad, h - 7f, 9.5f, p.muted, fonts.quicksand, 700, Align.RIGHT) }
    }

    private fun blocks(list: List<Art.Tile>, cols: Int, r: RectF, max: Float, titles: Boolean) {
        val rows = list.chunked(cols)
        val gap = if (cols > 5) 7f else 10f
        val lift = 5f
        val titleH = if (titles) 16f else 0f
        val rowGap = if (titles) 8f else 9f
        val cell = (r.width() - gap * (cols - 1)) / cols
        val s = min(max, min(cell, (r.height() - rowGap * (rows.size - 1)) / rows.size - lift - titleH))
        val total = rows.size * (s + lift + titleH) + rowGap * (rows.size - 1)
        var y = r.centerY() - total / 2
        for (row in rows) {
            val step = if (titles) cell + gap else min(cell + gap, s + 16f)
            val rowW = step * (row.size - 1) + (if (titles) cell else s)
            var x = if (titles) r.centerX() - rowW / 2 + (cell - s) / 2 else if (row.size == cols && step == cell + gap) r.left + (cell - s) / 2 else r.centerX() - rowW / 2
            for (t in row) {
                game(t, x, y, s, lift)
                if (titles) text(t.title, x + s / 2, y + s + lift + 13f, 11f, if (t.state == Art.State.LEFT) p.ink else p.muted, fonts.quicksand, 700, Align.CENTER, cell + gap - 4f)
                x += step
            }
            y += s + lift + titleH + rowGap
        }
    }

    /** A game's block: raised while it is left to play; once played it is pressed down, with the result on its corner. */
    private fun game(t: Art.Tile, x: Float, y: Float, s: Float, lift: Float) {
        val left = t.state == Art.State.LEFT
        val dy = if (left) 0f else lift - 1.5f
        val rad = s * .27f
        val b = RectF(x, y + dy, x + s, y + dy + s)
        val field = mix(p.bg, p.bg2, .5f)
        if (left) {
            shadow(RectF(b.left, b.top + lift, b.right, b.bottom + lift), rad)
            round(RectF(b.left, b.top + lift, b.right, b.bottom + lift), rad, t.edge)
            round(b, rad, t.color)
        } else {
            round(RectF(b.left, b.top + 1.5f, b.right, b.bottom + 1.5f), rad, mix(t.edge, field, .5f))
            round(b, rad, mix(t.color, field, .42f))
        }
        val pad = s * .19f
        t.icon?.let { svg(it, RectF(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad), 0xFFFFFFFF, if (left) 1f else .75f) }
        if (!left) {
            val r = (s * .2f).coerceIn(6.5f, 10f)
            val bx = b.right - r * .55f; val by = b.top + r * .55f
            circle(bx, by, r + 1.5f, p.surface)
            circle(bx, by, r, if (t.state == Art.State.LOST) p.bad else p.good)
            line.color = 0xFFFFFFFF.toInt(); line.strokeWidth = r * .3f; line.strokeCap = Paint.Cap.ROUND
            val k = r * .36f
            if (t.state == Art.State.LOST) { c.drawLine(bx - k, by - k, bx + k, by + k, line); c.drawLine(bx + k, by - k, bx - k, by + k, line) }
            else c.drawPath(Path().apply { moveTo(bx - k * 1.2f, by); lineTo(bx - k * .2f, by + k); lineTo(bx + k * 1.3f, by - k * .9f) }, line)
        }
    }

    // ---------- På håret: the week's podium ----------

    private fun podium(a: Art.Podium) {
        card(p.bg, p.bg2)
        if (h < 100) {
            // One row: your medal and wins, the cubes if there is room, and the fire.
            val fire = a.streak?.let { fireWidth(it, 28f) } ?: 0f
            if (w < 220) {
                val x = (w - 34f - 14f - fire) / 2
                a.place?.let { medal(it, x + 17f, h / 2, 17f) }
                a.streak?.let { fire(it, x + 48f, h / 2, 28f) }
                return
            }
            a.place?.let {
                medal(it, 36f, h / 2, 18f)
                text(it.sub.orEmpty(), 62f, h / 2 + 5f, 14f, p.ink, fonts.quicksand)
            }
            val from = 62f + width(a.place?.sub.orEmpty(), 14f, fonts.quicksand) + 14f
            val to = w - 18f - fire - 14f
            if (to - from >= 70f) cubes(a, RectF(from, 12f, to, h - 12f), labels = false)
            a.streak?.let { fire(it, w - 18f - fire, h / 2, 28f) }
            return
        }
        val pad = if (w < 200) 12f else 16f
        val side = w >= 220
        val podW = if (side) min(190f, w * .54f) else w - pad * 2
        steps(a.top, RectF(pad, pad + (if (h >= 200) 32f else 0f), pad + podW, h - pad - 3f))
        if (!side) return

        val l = pad + podW + (if (w >= 300) 18f else 12f); val r = w - pad
        val chipH = 32f
        val tall = h >= 200
        // Your place only if you aren't on the podium, and the fire, side by side when they fit.
        val place = a.place?.takeIf { pl -> a.top.none { it.me } && pl.n > 0 }
        val streak = a.streak
        if (streak != null) {
            val unit = " " + streak.unit
            var fw = fireWidth(streak, 20f) + 14f
            val withUnit = place == null && r - l >= fw + width(unit, 11f, fonts.quicksand)
            if (withUnit) fw += width(unit, 11f, fonts.quicksand)
            if (place == null || r - l >= fw + 40f) {
                val x = if (place == null) (l + r - fw) / 2 else r - fw
                block(RectF(x, pad, x + fw, pad + chipH), 11f, p.surface, edge())
                fire(streak, x + 7f, pad + chipH / 2, 20f)
                if (withUnit) text(unit, x + fw - 7f, pad + chipH / 2 + 5.2f, 11f, p.muted, fonts.quicksand, 700, Align.RIGHT)
                place?.let { medal(it, l + 16f, pad + chipH / 2, 15f) }
            } else place.let { medal(it, (l + r) / 2, pad + chipH / 2, 15f) }
        }
        cubes(a, RectF(l, pad + chipH + (if (tall) 22f else 12f), r, h - pad - (if (tall) 16f else 0f)), labels = true)
        if (tall) {
            text("Veckan", pad + 2f, pad + 23f, 22f, p.ink, fonts.quicksand)
            text(place?.sub ?: "vunna spel", (l + r) / 2, h - pad, 11f, p.muted, fonts.quicksand, 700, Align.CENTER)
        }
    }

    private fun steps(top: List<Art.Spot>, r: RectF) {
        val gap = 7f
        val cw = (r.width() - gap * 2) / 3
        val heights = listOf(1f, .74f, .54f)
        val colors = listOf(GOLD, SILVER, BRONZE)
        val textH = 32f
        val max = min(r.height() - textH - 5f, 190f)
        listOf(1, 0, 2).forEachIndexed { col, i ->
            // Early in the week the steps wait empty for someone to win.
            val s = top.getOrNull(i) ?: Art.Spot("–", "", false)
            val x = r.left + col * (cw + gap)
            val bh = max * heights[i]
            val b = RectF(x, r.bottom - 5f - bh, x + cw, r.bottom - 5f)
            block(b, 10f, colors[i].first, colors[i].second)
            text("${i + 1}", b.centerX(), b.top + min(bh / 2 + 8f, 34f), 22f, 0xFFFFFFFF, fonts.quicksand, 700, Align.CENTER)
            text(s.text, b.centerX(), b.top - 7f, 10f, p.muted, fonts.quicksand, 700, Align.CENTER, cw + 4f)
            if (s.me) {
                val nw = min(width(s.name, 12f, fonts.quicksand) + 14f, cw + gap)
                round(RectF(b.centerX() - nw / 2, b.top - 34f, b.centerX() + nw / 2, b.top - 18f), 8f, p.accent)
                text(s.name, b.centerX(), b.top - 22f, 12f, 0xFFFFFFFF, fonts.quicksand, 700, Align.CENTER, nw - 8f)
            } else text(s.name, b.centerX(), b.top - 21f, 12f, p.ink, fonts.quicksand, 700, Align.CENTER, cw + 4f)
        }
    }

    /** One little cube per game won, stacked on its weekday. */
    private fun cubes(a: Art.Podium, r: RectF, labels: Boolean) {
        val n = a.wins.size
        if (n == 0) return
        val bottom = r.bottom - if (labels) 13f else 0f
        val most = maxOf(a.wins.max(), 5)
        val slot = r.width() / n
        val s = min(slot - 2.5f, (bottom - r.top) / most - 1.5f).coerceIn(3f, 15f)
        val up = s + 1.5f
        a.wins.forEachIndexed { i, v ->
            val x = r.left + slot * i + (slot - s) / 2
            val today = i == a.today
            if (v == 0) round(RectF(x, bottom - 3f, x + s, bottom), 1.5f, mix(p.ink, p.bg2, .18f))
            for (k in 0 until v) {
                val b = RectF(x, bottom - up * (k + 1) + 1.5f, x + s, bottom - up * k)
                round(b, s * .24f, if (today) mix(p.accent, 0xFF000000, .8f) else mix(p.good, 0xFF000000, .8f))
                round(RectF(b.left, b.top, b.right, b.bottom - s * .16f), s * .24f, if (today) p.accent else p.good)
            }
            if (labels) text(a.labels.getOrNull(i).orEmpty(), x + s / 2, r.bottom, 9.5f, if (today) p.ink else p.muted, fonts.quicksand, 700, Align.CENTER)
        }
    }

    private fun medal(pl: Art.Place, cx: Float, cy: Float, r: Float) {
        val (face, side) = when (pl.n) { 1 -> GOLD; 2 -> SILVER; 3 -> BRONZE; else -> p.accent to mix(p.accent, 0xFF000000, .82f) }
        circle(cx, cy + r * .16f, r, side)
        circle(cx, cy - r * .06f, r, face)
        val t = if (pl.n > 0) "${pl.n}" else pl.text
        text(t, cx, cy + r * .36f, r * 1.15f, 0xFFFFFFFF, fonts.quicksand, 700, Align.CENTER, r * 1.7f)
    }

    private fun fireWidth(s: Art.Streak, size: Float) = size + 2f + width(s.text, size * .72f, fonts.quicksand)

    private fun fire(s: Art.Streak, x: Float, cy: Float, size: Float) {
        s.icon?.let { svg(it, RectF(x, cy - size / 2, x + size, cy + size / 2), s.color.of(night), 1f) }
        text(s.text, x + size + 2f, cy + size * .26f, size * .72f, p.ink, fonts.quicksand)
    }

    // ---------- shared ----------

    private fun card(from: Long, to: Long) {
        fill.shader = LinearGradient(0f, 0f, w * .35f, h, from.toInt(), to.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(0f, 0f, w, h), CORNER, CORNER, fill)
        fill.shader = null
    }

    /** På håret's raised block: a face, a darker edge under it, a soft shadow on the ground. */
    private fun block(b: RectF, rad: Float, face: Long, side: Long) {
        val under = RectF(b.left, b.top + 4f, b.right, b.bottom + 4f)
        shadow(under, rad)
        round(under, rad, side)
        round(b, rad, face)
    }

    private fun edge() = if (night) 0xFF1F1D2E else 0xFFCFD0D6

    private fun shadow(b: RectF, rad: Float) {
        for (i in 3 downTo 1) {
            fill.color = ((if (night) 0x12 else 0x09) shl 24) or (if (night) 0 else 0x3F3D56)
            c.drawRoundRect(RectF(b.left - i, b.top + 1f, b.right + i, b.bottom + i * 2f), rad + i, rad + i, fill)
        }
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

    private fun svg(source: String, box: RectF, color: Long, alpha: Float) {
        c.save()
        SvgIcon.of(source)?.draw(c, box, color.toInt(), alpha)
        c.restore()
    }

    private companion object {
        const val CORNER = 24f
        // The podium's colours on the site (public/style.css .pod): face and edge.
        val GOLD = 0xFFE9B949 to 0xFFC99A2E
        val SILVER = 0xFFB9BCCB to 0xFF9A9DB0
        val BRONZE = 0xFFD99A6C to 0xFFB97C50

        fun mix(a: Long, b: Long, share: Float): Long {
            fun ch(s: Int) = ((((a shr s) and 0xFF) * share + ((b shr s) and 0xFF) * (1 - share)).toLong().coerceIn(0, 255)) shl s
            return 0xFF000000 or ch(16) or ch(8) or ch(0)
        }
    }
}
