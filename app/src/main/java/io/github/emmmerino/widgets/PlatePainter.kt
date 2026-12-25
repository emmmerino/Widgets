package io.github.emmmerino.widgets

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Köksplanen's dinners as plates seen from above. A plate is a short text the app's MenuSource makes from
 * the dish (Plates.kt): "pizza", "soup:tomato", "bowl:curry+rice", "pasta:meatsauce",
 * "split:meatballs+mash+peas". Every plate is drawn in a circle of radius 50 round (0, 0) and scaled to
 * the size it gets. Unknown words draw an empty plate, so a new kind never breaks an old app.
 */
class PlatePainter(private val c: Canvas, private val night: Boolean) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private var rnd = Random(7)

    /** [ghost]: the colour of the dashed ring that stands for a day without a dinner. */
    fun draw(plate: String?, cx: Float, cy: Float, r: Float, ghost: Long) {
        rnd = Random(7)
        c.save()
        c.translate(cx, cy)
        c.scale(r / 50f, r / 50f)
        if (plate == null) nothing(ghost, r) else {
            val parts = plate.substringAfter(':', "").split('+').filter { it.isNotBlank() }
            when (plate.substringBefore(':')) {
                "pizza" -> pizza()
                "burger" -> burger(parts.firstOrNull())
                "tacos" -> tacos()
                "wrap" -> wrap()
                "pancakes" -> pancakes()
                "gratin" -> gratin(parts.firstOrNull())
                "pie" -> { plate(); bigger(.86f) { pie() } }
                "salad" -> salad(parts.firstOrNull())
                "soup" -> soup(parts.firstOrNull())
                "bowl" -> bowl(parts)
                "pasta" -> { plate(); bigger(1.17f) { pasta(0f, 0f, 29f); topping(parts) } }
                "macaroni" -> { plate(); bigger(1.1f) { macaroni(0f, 0f, 27f, 26); topping(parts) } }
                "noodles" -> { bowlRim(0xFF2F4858); wok(parts.firstOrNull()) }
                "split" -> { plate(); bigger(1.17f) { split(parts) } }
                "rester" -> lunchbox()
                "out" -> out()
                else -> { plate(); cutlery(0xFFB9C1B8) }
            }
        }
        c.restore()
    }

    // ---------- What the food lies on ----------

    private fun ground() = dot(0f, 2.5f, 49.5f, if (night) 0x55000000 else 0x24203028)

    private fun plate() {
        ground()
        dot(0f, 0f, 48f, 0xFFFFFDF7)
        ring(0f, 0f, 46.6f, 1.2f, 0xFF7FA58F)
        dot(0f, 0f, 36.5f, 0xFFF1EFE4)
        dot(0f, .8f, 35.5f, 0xFFFAF8EF)
    }

    private fun bowlRim(color: Long) {
        ground()
        dot(0f, 0f, 48f, color)
        dot(0f, 0f, 41.5f, shade(color, -.22f))
        ring(0f, 0f, 45f, 1.6f, shade(color, .25f))
    }

    private fun nothing(color: Long, r: Float) {
        line.pathEffect = DashPathEffect(floatArrayOf(7f, 8f), 0f)
        ring(0f, 0f, 44f, maxOf(2.4f, 70f / r), color)
        line.pathEffect = null
        val s = 11f
        stroke(maxOf(3.4f, 90f / r), color) { moveTo(-s, 0f); lineTo(s, 0f); moveTo(0f, -s); lineTo(0f, s) }
    }

    // ---------- Whole dishes ----------

    private fun pizza() {
        ground()
        dot(0f, 0f, 48f, 0xFFD9943F)
        dot(-1f, -1f, 45.5f, 0xFFEDB35C)
        dot(0f, 0f, 40f, 0xFFC93F24)
        dot(0f, 0f, 38f, 0xFFF7D276)
        scatter(9, 33f) { x, y -> blob(x, y, 7f, 0xFFFDEBB0) }
        for ((x, y) in listOf(-18f to -17f, 13f to -23f, 24f to 3f, 7f to 21f, -20f to 14f, 0f to -3f)) {
            dot(x, y, 7.2f, 0xFFA52A1C); dot(x - .4f, y - .6f, 6f, 0xFFCF4630); dot(x - 2f, y + 1.5f, 1.1f, 0xFFE9866B); dot(x + 2f, y - 2f, 1f, 0xFFE9866B)
        }
        leaf(-4f, -19f, 7f, 30f); leaf(-9f, 27f, 7f, 200f); leaf(17f, 14f, 6.5f, 120f); leaf(-30f, -2f, 6.5f, 80f)
        for (i in 0 until 4) turned(45f * i + 20f) { stroke(1.3f, 0xCCB06A22) { moveTo(-47f, 0f); lineTo(47f, 0f) } }
    }

    private fun burger(kind: String?) {
        plate()
        for (i in 0 until 11) turned(i * 360f / 11 + 8) { dot(29.5f, 0f, 6.5f, if (i % 2 == 0) 0xFF6DAE4A else 0xFF8CC65C) }
        turned(20f) { fill.color = 0xFFF7BE3B.toInt(); c.drawRoundRect(RectF(-25f, -25f, 25f, 25f), 4f, 4f, fill) }
        turned(65f) { if (kind == "halloumi") { fill.color = 0xFFF8EBC4.toInt(); c.drawRoundRect(RectF(-24f, -24f, 24f, 24f), 4f, 4f, fill) } }
        dot(0f, 1f, 27.5f, 0xFFA8622A)
        dot(0f, 0f, 27f, 0xFFD48A3E)
        dot(-2f, -3f, 21f, 0xFFE3A254)
        dot(-6f, -8f, 11f, 0xFFEDB86F)
        scatter(17, 20f) { x, y -> turned(x * 9, x, y) { oval(x, y, 2f, 1.15f, 0xFFFFF3D6) } }
    }

    private fun tacos() {
        plate()
        for ((i, y) in listOf(-17f, 2f, 21f).withIndex()) turned(-14f + i * 5f, 0f, y) {
            val w = if (i == 1) 31f else 26f
            oval(0f, y - 3f, w, 10.5f, 0xFFDB9B3A)
            // Filling along the opening, then the front half of the shell over it.
            for (k in -5..5) dot(k * w / 6.4f, y - 7f + (k * k) * .16f, 4.4f, listOf(0xFF7BB850, 0xFF8B3F22, 0xFFD8432B, 0xFFF9D25C, 0xFF5E9C3E, 0xFF9A4A2A)[(k + 5 + i) % 6])
            path(0xFFF2BE5B) { moveTo(-w, y - 4f); quadTo(0f, y - 1f, w, y - 4f); quadTo(w * .8f, y + 9f, 0f, y + 9.5f); quadTo(-w * .8f, y + 9f, -w, y - 4f); close() }
            for (k in -2..2) dot(k * w * .32f, y + 3f - (k * k) * .5f, 1f, 0xFFD9983A)
        }
    }

    private fun wrap() {
        plate()
        for (i in 0 until 4) turned(i * 90f + 12f) {
            path(0xFFC98534) { moveTo(3.5f, 3.5f); lineTo(33f, 5f); quadTo(29f, 27f, 5f, 33f); close() }
            path(0xFFF0C980) { moveTo(3.5f, 2.5f); lineTo(32f, 4f); quadTo(27.5f, 25.5f, 4f, 31f); close() }
            stroke(1.8f, 0xFFB87631) { moveTo(9f, 8f); lineTo(24f, 9f); moveTo(8f, 14f); lineTo(20f, 17f); moveTo(7f, 21f); lineTo(13f, 23f) }
            stroke(2.6f, 0xFF6DAE4A) { moveTo(4.5f, 4f); lineTo(30f, 4.6f) }
            dot(13f, 4.4f, 1.8f, 0xFFD8432B); dot(23f, 4.8f, 1.8f, 0xFFF9D25C)
        }
        dot(0f, 0f, 8.5f, 0xFFE4E8DC); dot(0f, 0f, 7f, 0xFFFFFFFF); dill(0f, 0f, 4f)
    }

    private fun pancakes() {
        plate()
        for ((i, o) in listOf(4f to 4f, -3f to 2f, 1f to -2f).withIndex()) {
            dot(o.first, o.second + 1f, 28f - i, 0xFFB9702B); dot(o.first, o.second, 27.5f - i, 0xFFE9B45F)
            ring(o.first, o.second, 25f - i, 1.6f, 0xFFD6943F)
        }
        scatter(12, 21f) { x, y -> blob(x, y - 2f, 3.2f, 0x66C07A30) }
        blob(0f, -1f, 12f, 0xFFB3203A); blob(-2f, -3f, 8f, 0xFFD03A52)
        dot(9f, 5f, 4f, 0xFF3D4E8C); dot(8.2f, 4.2f, 1.2f, 0xFF8090CC); dot(2f, 9f, 3.6f, 0xFF3D4E8C); dot(1.2f, 8.2f, 1.1f, 0xFF8090CC)
        blob(-4f, -6f, 6f, 0xFFFFFAF0)
    }

    private fun gratin(kind: String?) {
        c.save(); c.rotate(-8f)
        fun box(x: Float, y: Float, rad: Float, color: Long, dy: Float = 0f) { fill.color = color.toInt(); c.drawRoundRect(RectF(-x, -y + dy, x, y + dy), rad, rad, fill) }
        box(48f, 13f, 7f, if (night) 0x55000000 else 0x24203028, 3f); box(42f, 34f, 11f, if (night) 0x55000000 else 0x24203028, 3f)
        box(48f, 11f, 6f, 0xFFBF4A2D); box(42f, 34f, 11f, 0xFFD65F3C); box(37.5f, 29.5f, 8f, 0xFF9E3A22)
        box(36.5f, 28.5f, 7f, 0xFFF0B849)
        c.clipRect(-36.5f, -28.5f, 36.5f, 28.5f)
        scatterBox(15, 32f, 24f) { x, y -> blob(x, y, 8f, 0xFFF9D67C) }
        scatterBox(12, 32f, 24f) { x, y -> blob(x, y, 4.5f, 0xFFD08A2C) }
        when (kind) {
            "pineapple" -> scatterBox(6, 28f, 20f) { x, y -> ring(x, y, 5f, 3.6f, 0xFFFFE36B) }
            "cabbage" -> scatterBox(7, 28f, 20f) { x, y -> blob(x, y, 6f, 0xFFB7CF80) }
            else -> scatterBox(7, 30f, 22f) { x, y -> blob(x, y, 4.5f, 0xFFC5432A) }
        }
        leaf(-3f, -3f, 8f, 20f); leaf(4f, 3f, 7f, 160f)
        c.restore()
    }

    private fun pie() {
        for (i in 0 until 26) turned(i * 360f / 26) { dot(43f, 0f, 5.8f, 0xFFC98636) }
        dot(0f, 0f, 43f, 0xFFDEA04C); dot(0f, 0f, 37f, 0xFFF5CB62)
        scatter(9, 30f) { x, y -> blob(x, y, 6f, 0xFFFBDE8D) }
        scatter(8, 28f) { x, y -> blob(x, y, 3.6f, 0xFFD27B62) }
        for ((x, y) in listOf(-16f to -14f, 15f to -12f, 4f to 17f, -20f to 11f)) broccoli(x, y, 5.5f)
        // A slice is already taken: the plate shows through.
        path(0xFFFAF8EF) { moveTo(0f, 0f); lineTo(41f, 6f); lineTo(49f, 16f); lineTo(40f, 32f); lineTo(29f, 29f); close() }
        path(0xFFC98636) { moveTo(0f, 0f); lineTo(41f, 6f); lineTo(41f, 9f); lineTo(1f, 3f); close() }
    }

    private fun salad(kind: String?) {
        bowlRim(0xFFE0B03C)
        clipped(41.5f) {
            scatter(26, 36f) { x, y -> turned(x * 7f + y * 5f, x, y) { oval(x, y, 11f, 7f, if ((x + y) > 0) 0xFF79B34F else 0xFF5B9A3F); stroke(1f, 0x88E4F2C8) { moveTo(x - 8f, y); lineTo(x + 8f, y) } } }
            if (kind == "pasta") macaroni(0f, 0f, 30f, 12)
            for ((x, y) in listOf(-20f to -12f, 18f to -18f, 8f to 24f)) tomato(x, y, 6f)
            for ((x, y) in listOf(-14f to 18f, 24f to 6f, -2f to -26f)) cucumber(x, y, 6.5f)
            chicken(0f, 0f, .75f)
        }
    }

    private fun soup(kind: String?) {
        val (rim, base) = when (kind) {
            "tomato" -> 0xFF2D6A4D to 0xFFD9532C
            "lentil" -> 0xFF2F4858 to 0xFFE58A2E
            "goulash" -> 0xFF2F4858 to 0xFFA63B1E
            "noodle" -> 0xFFB6452C to 0xFFE9BF62
            else -> 0xFF2D6A4D to 0xFFEFDD9C
        }
        bowlRim(rim)
        dot(0f, 0f, 38.5f, shade(base, -.12f)); dot(0f, .8f, 37.3f, base)
        clipped(36f) {
            when (kind) {
                "goulash" -> { scatter(13, 30f) { x, y -> when ((rnd.nextInt(9) + (x + 40).toInt()) % 3) { 0 -> blob(x, y, 6.5f, 0xFF6B2C17); 1 -> blob(x, y, 6f, 0xFFEFC765); else -> blob(x, y, 4.2f, 0xFFDE4A2A) } } }
                "noodle" -> { pasta(0f, 2f, 25f); chicken(4f, -4f, .6f); scatter(6, 28f) { x, y -> dot(x, y, 4f, 0xFFEE8A35); dot(x, y, 2f, 0xFFF6A659) } }
                else -> {
                    stroke(4.5f, 0xEEFFF8E8) { moveTo(-20f, 3f); cubicTo(-16f, -20f, 18f, -20f, 18f, 0f); cubicTo(18f, 15f, -8f, 14f, -7f, 2f); cubicTo(-6f, -6f, 6f, -5f, 6f, 1f) }
                }
            }
            scatter(12, 28f) { x, y -> turned(x * 11, x, y) { oval(x, y, 2.3f, 1.2f, 0xFF4E8F3A) } }
        }
        if (kind != "goulash" && kind != "noodle") { leaf(2f, 1f, 9f, -30f); leaf(-2f, 3f, 8f, 150f) }
    }

    /** A stew or curry; with "rice" (or another side) as second part it lies next to it in the bowl. */
    private fun bowl(parts: List<String>) {
        val kind = parts.firstOrNull()
        val (rim, base) = when (kind) {
            "redcurry" -> 0xFF2D6A4D to 0xFFE2703A
            "chili" -> 0xFF2F4858 to 0xFF9C3018
            "stroganoff" -> 0xFF2D6A4D to 0xFFE08F5E
            "fish" -> 0xFF2F4858 to 0xFFDD5B34
            "sweetsour" -> 0xFF2F4858 to 0xFFE5682C
            else -> 0xFFB6452C to 0xFFEBB23C
        }
        bowlRim(rim)
        clipped(39f) {
            dot(0f, 0f, 39f, base); dot(4f, 6f, 30f, shade(base, .07f))
            when (kind) {
                "chili" -> { scatter(13, 34f) { x, y -> turned(x * 9, x, y) { oval(x, y, 5f, 3.2f, 0xFF5B1A12); oval(x - 1f, y - 1f, 2.6f, 1f, 0xFF92433A) } }; scatter(9, 33f) { x, y -> dot(x, y, 2.8f, 0xFFF9CF4A) }; scatter(7, 32f) { x, y -> blob(x, y, 4.5f, 0xFFC94B2C) } }
                "stroganoff" -> for ((x, y) in listOf(12f to -20f, 24f to -4f, 8f to 0f, 22f to 15f, 5f to 22f, -8f to 31f)) turned(x * 6, x, y) { stroke(7.5f, 0xFFB64A34) { moveTo(x - 6f, y); lineTo(x + 6f, y) }; stroke(5f, 0xFFD9735A) { moveTo(x - 6f, y - .6f); lineTo(x + 6f, y - .6f) } }
                "fish" -> { for ((x, y) in listOf(12f to -14f, -12f to 8f, 10f to 18f)) { blob(x, y, 9f, 0xFFF9EBDC); stroke(1f, 0xFFE3CDB6) { moveTo(x - 5f, y - 2f); lineTo(x + 5f, y - 3f); moveTo(x - 5f, y + 3f); lineTo(x + 5f, y + 2f) } }; shrimp(-14f, -14f, 9f); shrimp(26f, 4f, 8f) }
                else -> {
                    for ((x, y) in listOf(14f to -17f, 24f to 2f, 8f to 4f, 15f to 21f, -2f to 27f)) { blob(x, y + 1f, 7.5f, 0xFFB87A34); blob(x, y, 7f, if ("halloumi" in parts) 0xFFFAEBBE else 0xFFF3CF90) }
                    if (kind == "sweetsour") for ((x, y) in listOf(28f to -14f, 2f to 14f, 27f to 14f)) { ring(x, y, 4f, 3.4f, 0xFFFFE065) }
                    for ((x, y) in listOf(4f to -9f, 30f to -9f, 25f to 24f)) turned(x * 13, x, y) { stroke(3.4f, 0xFFD23A28) { moveTo(x - 4f, y); quadTo(x, y - 3f, x + 4f, y) } }
                }
            }
            if ("rice" in parts) {
                c.save(); c.rotate(-22f)
                path(0xFFE2D8BB) { moveTo(-6f, -45f); cubicTo(0f, -20f, -16f, 14f, -5f, 45f); lineTo(-50f, 45f); lineTo(-50f, -45f); close() }
                path(0xFFFCF8EA) { moveTo(-9f, -45f); cubicTo(-2f, -20f, -18f, 14f, -7f, 45f); lineTo(-50f, 45f); lineTo(-50f, -45f); close() }
                c.restore()
                grains(-23f, 8f, 17f, 20); grains(-20f, -14f, 14f, 16)
            }
            if (kind == "chili") { blob(-3f, -4f, 9f, 0xFFFFFDF6) }
        }
        leaf(3f, -3f, 8f, -20f); leaf(8f, 3f, 7f, 70f); leaf(-2f, 4f, 6.5f, 170f)
    }

    private fun wok(kind: String?) {
        clipped(40f) {
            dot(0f, 0f, 40f, 0xFF8A5A2B)
            noodles(0f, 0f, 38f)
            if (kind == "rice") { dot(0f, 0f, 39f, 0xFFE9C988); grains(0f, 0f, 36f, 60, 0xFFFFF4D2, 0xFFCF9F55) }
            for ((x, y) in listOf(-17f to -14f, 20f to 9f)) broccoli(x, y, 8f)
            for ((x, y) in listOf(12f to -20f, -20f to 13f, 3f to 25f)) turned(x * 8, x, y) { stroke(4.4f, 0xFFD6402B) { moveTo(x - 6f, y); quadTo(x, y - 5f, x + 6f, y) } }
            for ((x, y) in listOf(-4f to -27f, 28f to -8f, -28f to -2f)) { dot(x, y, 4.6f, 0xFFE67F2D); dot(x, y, 2.4f, 0xFFF3A055) }
            if (kind == "rice") { shrimp(-3f, -3f, 10f); shrimp(11f, 18f, 9f); shrimp(-14f, 22f, 8f) }
            else for ((x, y) in listOf(0f to -6f, 7f to 9f, -9f to 4f)) { blob(x, y + 1f, 7.5f, 0xFFA8692C); blob(x, y, 7f, 0xFFE8BC78) }
            scatter(10, 30f) { x, y -> oval(x, y, 1.6f, 1f, 0xFFFFF6DC) }
        }
        stroke(4.6f, 0xFF7A4520) { moveTo(-20f, 50f); lineTo(48f, -22f); moveTo(-9f, 54f); lineTo(53f, -14f) }
        stroke(1.4f, 0xFFB57A45) { moveTo(-20.5f, 49f); lineTo(47.5f, -23f); moveTo(-9.5f, 53f); lineTo(52.5f, -15f) }
    }

    private fun lunchbox() {
        c.save(); c.rotate(-10f)
        fun box(l: Float, t: Float, r: Float, b: Float, rad: Float, color: Long) { fill.color = color.toInt(); c.drawRoundRect(RectF(l, t, r, b), rad, rad, fill) }
        box(-44f, -30f, 44f, 36f, 13f, if (night) 0x55000000 else 0x24203028)
        box(-44f, -33f, 44f, 33f, 13f, 0xFFC98F14); box(-41f, -30f, 41f, 30f, 11f, 0xFFF0C24A)
        box(-37f, -26f, -1.5f, 26f, 8f, 0xFFFFF6DA); box(1.5f, -26f, 37f, -1.5f, 8f, 0xFFFFF6DA); box(1.5f, 1.5f, 37f, 26f, 8f, 0xFFFFF6DA)
        c.save(); c.clipRect(-37f, -26f, -1.5f, 26f); pasta(-19f, 0f, 16f); blob(-19f, 1f, 10f, 0xFFA63A22); leaf(-19f, 0f, 7f, -30f); c.restore()
        meatball(11f, -14f, 6.4f); meatball(22f, -10f, 6.4f); meatball(29f, -18f, 5.8f); meatball(18f, -20f, 5.4f)
        broccoli(12f, 14f, 6.5f); tomato(26f, 11f, 5.6f); cucumber(28f, 19f, 5f); broccoli(19f, 19f, 5f)
        c.restore()
    }

    private fun out() {
        ground()
        dot(0f, 0f, 48f, 0xFFB6452C); ring(0f, 0f, 43f, 1.6f, 0xFFE9A98F)
        cutlery(0xFFFFF6E6)
    }

    private fun cutlery(color: Long) {
        // Fork left, knife right.
        stroke(3.4f, color) { moveTo(-11f, 24f); lineTo(-11f, -4f) }
        stroke(2.6f, color) { moveTo(-18f, -24f); lineTo(-18f, -12f); quadTo(-18f, -4f, -11f, -4f); quadTo(-4f, -4f, -4f, -12f); lineTo(-4f, -24f); moveTo(-11f, -24f); lineTo(-11f, -6f) }
        stroke(3.4f, color) { moveTo(11f, 24f); lineTo(11f, 2f) }
        path(color) { moveTo(9.4f, 4f); lineTo(9.4f, -25.5f); cubicTo(19f, -21f, 19.5f, -6f, 17.5f, 4f); close() }
    }

    // ---------- Protein + side + something green ----------

    private fun split(parts: List<String>) {
        val main = parts.getOrNull(0); val side = parts.getOrNull(1); val extra = parts.getOrNull(2)
        c.save(); c.rotate(-8f)
        when (side) {
            "spaghetti" -> pasta(-14f, -3f, 19f)
            "macaroni" -> macaroni(-14f, -2f, 18f, 17)
            "noodles" -> noodles(-14f, -3f, 19f)
            "rice" -> { blob(-14f, -2f, 19.5f, 0xFFDDD2B2); blob(-14.5f, -3f, 19f, 0xFFFFFCF0); grains(-14.5f, -3f, 15f, 26) }
            "bulgur" -> { blob(-14f, -3f, 19f, 0xFFD9AE66); clump(-14f, -3f, 17f, 60) { x, y -> dot(x, y, 1.5f, if (rnd.nextBoolean()) 0xFFF1D193 else 0xFFBE8C42) } }
            "mash" -> { blob(-14f, -2f, 19.5f, 0xFFDDB95F); blob(-14.5f, -3.5f, 19f, 0xFFF9E3A0); stroke(2.4f, 0xFFE3C26C) { moveTo(-26f, -5f); cubicTo(-24f, -19f, -3f, -17f, -5f, -4f); cubicTo(-7f, 6f, -20f, 5f, -18f, -4f); cubicTo(-17f, -8f, -12f, -8f, -12f, -5f) }; dot(-14f, -5f, 3.6f, 0xFFFFCB3D) }
            "wedges" -> for ((i, q) in listOf(-22f to -12f, -9f to -17f, -24f to 2f, -10f to -3f, -18f to 13f).withIndex()) turned(i * 47f - 30f, q.first, q.second) { wedge(q.first, q.second) }
            "fries" -> for (i in 0 until 15) { val x = -15f + rnd.nextInt(17) - 8f; val y = -3f + rnd.nextInt(25) - 12f; turned(rnd.nextInt(150).toFloat(), x, y) { fill.color = 0xFFD08F25.toInt(); c.drawRoundRect(RectF(x - 10f, y - 1.6f, x + 10f, y + 2.8f), 1f, 1f, fill); fill.color = 0xFFF8CD58.toInt(); c.drawRoundRect(RectF(x - 10f, y - 2.4f, x + 10f, y + 1.6f), 1f, 1f, fill) } }
            "roots" -> { for ((i, q) in listOf(-22f to -11f, -8f to -18f, -18f to 11f).withIndex()) turned(i * 60f, q.first, q.second) { wedge(q.first, q.second) }; for ((i, q) in listOf(-26f to 1f, -12f to -4f, -5f to 14f).withIndex()) turned(i * 55f - 40f, q.first, q.second) { stroke(6f, 0xFFD96F1E) { moveTo(q.first - 7f, q.second); lineTo(q.first + 7f, q.second) }; stroke(3f, 0xFFF39A48) { moveTo(q.first - 7f, q.second - 1f); lineTo(q.first + 6f, q.second - 1f) } } }
            "bread" -> { blob(-14f, -1f, 20f, 0xFFB9782F); blob(-14f, -3f, 19.5f, 0xFFEFC98A); scatterAt(-14f, -3f, 7, 14f) { x, y -> blob(x, y, 3f, 0xFFD09A4E) } }
            "potatoes" -> for ((x, y) in listOf(-21f to -11f, -6f to -16f, -23f to 5f, -9f to 0f)) potato(x, y)
            null -> {}
        }
        c.restore()
        val x = if (side == null) 0f else 13f
        when (main) {
            "meatballs" -> { blob(x, 5f, 15f, 0xFFC79A66); for ((a, b) in listOf(-7f to -5f, 6f to -8f, 0f to 5f, 12f to 3f, -9f to 8f, 6f to 14f)) meatball(x + a, 4f + b, 6.6f); blob(x + 12f, 20f, 5f, 0xFFB01E33); dot(x + 11f, 19f, 1.4f, 0xFFE4657A) }
            "sausage" -> for ((i, q) in listOf(-6f to -9f, 7f to -8f, -1f to 2f, 12f to 4f, 4f to 14f).withIndex()) { dot(x + q.first, 3f + q.second + 1f, 7.6f, 0xFF9C3F28); dot(x + q.first, 3f + q.second, 7.4f, 0xFFBE5338); dot(x + q.first, 3f + q.second, 6f, if (i % 2 == 0) 0xFFE58B70 else 0xFFDD7E62) }
            "grillsausage" -> for (o in listOf(-6f, 7f)) turned(-58f, x + o, 4f) { stroke(10.5f, 0xFF8A3A1F) { moveTo(x + o - 14f, 5f); quadTo(x + o, 1f, x + o + 14f, 5f) }; stroke(8f, 0xFFC0603A) { moveTo(x + o - 14f, 4f); quadTo(x + o, 0f, x + o + 14f, 4f) }; for (k in -2..2) stroke(1.6f, 0xFF6E2C16) { moveTo(x + o + k * 5.6f - 1.5f, -1.5f); lineTo(x + o + k * 5.6f + 1.5f, 5f) } }
            "chicken" -> chicken(x, 4f, 1.15f)
            "drumstick" -> { drumstick(x - 3f, 0f, 40f); drumstick(x + 7f, 10f, 18f) }
            "whitefish" -> { fish(x, 4f, 0xFFB98F58, 0xFFF9E6C8, 0xFFD9B988); lemon(x + 9f, 17f, 7.5f) }
            "salmon" -> { fish(x, 4f, 0xFFD2603A, 0xFFF58F68, 0xFFFFC7A8); lemon(x + 9f, 17f, 7.5f) }
            "fishsticks" -> for ((i, q) in listOf(-7f to -9f, 3f to -1f, 11f to 9f).withIndex()) turned(-52f + i * 9f, x + q.first, 5f + q.second) { stick(x + q.first, 5f + q.second) }
            "pork" -> for ((i, q) in listOf(6f to -11f, 1f to -1f, 6f to 9f, 3f to 18f).withIndex()) { oval(x + q.first, 1f + q.second + 1.2f, 11.5f, 8.2f, 0xFF6F3A1F); oval(x + q.first, 1f + q.second, 11f, 7.6f, 0xFF9B5830); oval(x + q.first - .5f, .4f + q.second, 9f, 5.8f, if (i % 2 == 0) 0xFFEBB79B else 0xFFE4AB8D) }
            "patty" -> { blob(x, 6f, 17f, 0xFFC79A66); for ((a, b) in listOf(-3f to -5f, 6f to 8f)) { oval(x + a, 5f + b + 1.5f, 11.5f, 9.5f, 0xFF4A2513); oval(x + a, 5f + b, 11f, 9f, 0xFF7C4526); oval(x + a - 2f, 3f + b, 6f, 4f, 0xFF97593A) } }
            "meatloaf" -> { blob(x, 7f, 17f, 0xFFC79A66); for (i in 0 until 3) turned(-20f, x, 4f) { fill.color = 0xFF56290F.toInt(); c.drawRoundRect(RectF(x - 13f, -11f + i * 10f, x + 12f, i * 10f + 1f), 5f, 5f, fill); fill.color = 0xFF8C5030.toInt(); c.drawRoundRect(RectF(x - 12f, -10.5f + i * 10f, x + 11f, i * 10f - 1.5f), 4f, 4f, fill) } }
            "halloumi" -> for ((i, q) in listOf(-4f to -9f, 7f to 0f, 0f to 11f).withIndex()) turned(-25f + i * 16f, x + q.first, 4f + q.second) { val a = x + q.first; val b = 4f + q.second; fill.color = 0xFFD9BC74.toInt(); c.drawRoundRect(RectF(a - 11f, b - 5f, a + 11f, b + 7.5f), 2.5f, 2.5f, fill); fill.color = 0xFFFBEFC8.toInt(); c.drawRoundRect(RectF(a - 11f, b - 6.5f, a + 11f, b + 5.5f), 2.5f, 2.5f, fill); for (k in -1..1) stroke(2f, 0xFFB47A35) { moveTo(a + k * 6f - 2f, b - 5f); lineTo(a + k * 6f + 2f, b + 4f) } }
            "kebab" -> { for (i in 0 until 12) { val a = x + rnd.nextInt(24) - 12f; val b = 4f + rnd.nextInt(26) - 13f; turned(rnd.nextInt(180).toFloat(), a, b) { stroke(5f, if (i % 2 == 0) 0xFF8A4A26 else 0xFFA9653A) { moveTo(a - 6f, b); quadTo(a, b - 3f, a + 6f, b) } } }; blob(x + 3f, 5f, 7f, 0xFFFFFBF0) }
            "bacon" -> for (o in listOf(-7f, 3f, 13f)) bacon(x + o, 3f)
            "egg" -> egg(x, 4f, 15f)
            "hash" -> {}
        }
        if (parts.firstOrNull() == "hash") {
            clump(0f, 0f, 29f, 60) { a, b -> turned(a * 9 + b, a, b) { fill.color = when (rnd.nextInt(5)) { 0 -> 0xFFB65A41; 1 -> 0xFFF7DD92; 2 -> 0xFFD9983F; else -> 0xFFEDBE5E }.toInt(); c.drawRoundRect(RectF(a - 4f, b - 4f, a + 4f, b + 4f), 1.4f, 1.4f, fill) } }
            egg(3f, -3f, 15f); for ((a, b) in listOf(-19f to 13f, -12f to 21f)) { dot(a, b, 6f, 0xFF6E1436); ring(a, b, 3.4f, 1f, 0xFFA8406A) }
        }
        when (extra) {
            "peas" -> clump(-6f, 24f, 9f, 13) { a, b -> dot(a, b + .5f, 2.9f, 0xFF4E8F3A); dot(a, b, 2.7f, 0xFF7FC258); dot(a - .8f, b - .8f, .8f, 0xFFC5E8A5) }
            "beans" -> for (i in 0 until 5) stroke(3.4f, if (i % 2 == 0) 0xFF4E8F3A else 0xFF6DAE4A) { moveTo(-20f + i * 1.5f, 19f + i * 2.6f); quadTo(-8f, 16f + i * 3f, 3f + i, 21f + i * 2.4f) }
            "broccoli" -> { broccoli(-9f, 24f, 8f); broccoli(2f, 27f, 6.5f); broccoli(-19f, 19f, 6.5f) }
            "salad" -> { for ((a, b) in listOf(-17f to 20f, -7f to 25f, 2f to 28f)) turned(a * 9, a, b) { oval(a, b, 8f, 5.4f, 0xFF6DAE4A); stroke(1f, 0xAAE4F2C8) { moveTo(a - 6f, b); lineTo(a + 6f, b) } }; tomato(-10f, 21f, 4.6f); cucumber(-1f, 25f, 5f) }
            "dill" -> { dill(-16f, 2f, 6f); dill(-6f, -8f, 5f); dill(14f, 0f, 5f); cucumber(-8f, 23f, 6f); cucumber(-16f, 19f, 5.6f) }
            "tomato" -> { tomato(-12f, 21f, 5.6f); tomato(-2f, 26f, 5.2f); leaf(-7f, 26f, 6f, 40f) }
        }
    }

    private fun topping(parts: List<String>) {
        for (t in parts) when (t) {
            "meatsauce" -> { blob(0f, 1f, 17.5f, 0xFF7C2413); blob(0f, 0f, 16.5f, 0xFFB23E24); scatter(16, 13f) { x, y -> blob(x, y, 2.8f, if (x > 0) 0xFF7E2A17 else 0xFFCF5B3C) }; scatter(12, 10f) { x, y -> turned(x * 20, x, y) { oval(x, y, 1.8f, .9f, 0xFFFFF3CC) } }; leaf(-2f, -2f, 8f, -40f); leaf(3f, 1f, 7f, 100f) }
            "tomatosauce" -> { blob(0f, 0f, 17f, 0xFFB93319); blob(-1f, -1f, 15f, 0xFFD9492B); scatter(6, 12f) { x, y -> blob(x, y, 3.2f, 0xFFEB7350) } }
            "mozzarella" -> { for ((x, y) in listOf(-9f to -6f, 9f to -7f, 1f to 10f)) { dot(x, y + .8f, 5.6f, 0xFFD9D3C2); dot(x, y, 5.4f, 0xFFFFFFFA) }; leaf(-1f, -1f, 8f, -40f); leaf(4f, 3f, 7f, 80f) }
            "chorizo" -> { for ((x, y) in listOf(-12f to -9f, 10f to -12f, 14f to 7f, -4f to 13f, 0f to -1f)) { dot(x, y, 6f, 0xFF8E2416); dot(x, y, 4.9f, 0xFFC2452C); dot(x - 1.5f, y + 1f, 1f, 0xFFF0A68F); dot(x + 1.5f, y - 1.5f, .9f, 0xFFF0A68F) }; leaf(6f, 1f, 7f, 40f) }
            "bacon" -> { for ((x, y) in listOf(-13f to -10f, 8f to -15f, 15f to 6f, -9f to 13f, 6f to 16f, -19f to 3f)) turned(x * 13f + y, x, y) { fill.color = 0xFFA63A2A.toInt(); c.drawRoundRect(RectF(x - 5f, y - 2.6f, x + 5f, y + 2.6f), 1.2f, 1.2f, fill); fill.color = 0xFFF2B6A0.toInt(); c.drawRect(x - 5f, y - .6f, x + 5f, y + .8f, fill) }; dot(0f, 0f, 7.6f, 0xFFEB9C1D); dot(0f, -.4f, 7f, 0xFFFDB92E); dot(-2f, -2.6f, 2f, 0xFFFFE08A) }
            "salmon" -> { for ((x, y) in listOf(-12f to -7f, 9f to -11f, 11f to 8f, -5f to 11f)) { blob(x, y + 1f, 7f, 0xFFD2603A); blob(x, y, 6.6f, 0xFFF58F68); stroke(1.1f, 0xFFFFCDB2) { moveTo(x - 4f, y - 1.5f); lineTo(x + 4f, y - 2.5f); moveTo(x - 4f, y + 2f); lineTo(x + 4f, y + 1f) } }; for ((x, y) in listOf(-1f to -2f, -18f to 6f, 18f to -2f, 3f to 19f, -3f to -18f)) leaf(x, y, 7f, x * 17f) }
            "pesto" -> { scatter(16, 22f) { x, y -> blob(x, y, 3.8f, 0xCC5C9A35) }; for ((x, y) in listOf(-15f to 5f, 13f to 11f)) broccoli(x, y, 7f); chicken(0f, -4f, .8f) }
            "chicken" -> chicken(0f, 0f, .85f)
            "sausage" -> for ((x, y) in listOf(-11f to -8f, 9f to -10f, 13f to 8f, -4f to 12f, 0f to 0f)) { dot(x, y + .8f, 6.6f, 0xFF9C3F28); dot(x, y, 6.4f, 0xFFBE5338); dot(x, y, 5.1f, 0xFFE58B70) }
        }
    }

    // ---------- Ingredients ----------

    private fun pasta(x: Float, y: Float, r: Float) = strands(x, y, r, 0xFFD9A43D, 0xFFF9DC8A, 0xFFEBBE5B)
    private fun noodles(x: Float, y: Float, r: Float) = strands(x, y, r, 0xFFB97B33, 0xFFF0C77C, 0xFFD9A052)

    private fun strands(x: Float, y: Float, r: Float, deep: Long, light: Long, mid: Long) {
        blob(x, y + 1f, r, deep)
        for (i in 0 until 26) {
            val rr = r * (.95f - i * .032f)
            val o = r * .1f
            val cx = x + (rnd.nextFloat() - .5f) * o; val cy = y + (rnd.nextFloat() - .5f) * o
            line.color = (if (i % 3 == 0) mid else light).toInt(); line.strokeWidth = 1.75f
            c.drawArc(RectF(cx - rr, cy - rr * .94f, cx + rr, cy + rr * .94f), rnd.nextInt(360).toFloat(), 120f + rnd.nextInt(170), false, line)
        }
    }

    private fun macaroni(x: Float, y: Float, r: Float, n: Int) = clump(x, y, r, n) { a, b ->
        turned(rnd.nextInt(360).toFloat(), a, b) {
            stroke(6.4f, 0xFFCF9630) { moveTo(a - 5f, b + 2.6f); quadTo(a, b - 3.4f, a + 5f, b + 2.6f) }
            stroke(4.8f, 0xFFF8D57A) { moveTo(a - 5f, b + 2f); quadTo(a, b - 4f, a + 5f, b + 2f) }
            dot(a + 5.4f, b + 2.4f, 1.3f, 0xFFB87F22)
        }
    }

    private fun grains(x: Float, y: Float, r: Float, n: Int, light: Long = 0xFFFFFFFF, dark: Long = 0xFFDBCFA9) = clump(x, y, r, n) { a, b ->
        val t = rnd.nextInt(180).toFloat()
        turned(t, a, b) { oval(a, b + .6f, 2.5f, 1.1f, dark); oval(a, b, 2.4f, 1f, light) }
    }

    private fun meatball(x: Float, y: Float, r: Float) { dot(x, y + 1f, r, 0xFF472211); dot(x, y, r * .97f, 0xFF7F4727); dot(x - r * .25f, y - r * .3f, r * .5f, 0xFF9F6340) }

    private fun chicken(x: Float, y: Float, s: Float) = turned(-35f, x, y) {
        fun fillet(k: Float, color: Long, dy: Float) = path(color) {
            moveTo(x - 17f * s * k, y + dy); cubicTo(x - 17f * s * k, y - 13f * s * k + dy, x + 4f * s, y - 13f * s * k + dy, x + 18f * s * k, y - 2f * s + dy)
            cubicTo(x + 15f * s * k, y + 9f * s * k + dy, x - 14f * s * k, y + 14f * s * k + dy, x - 17f * s * k, y + dy); close()
        }
        fillet(1f, 0xFFA3621F, 1.4f * s); fillet(.97f, 0xFFE2A250, 0f); fillet(.72f, 0xFFF0BD74, -1.4f * s)
        for (k in -1..1) stroke(2f * s, 0xFF9A5520) { moveTo(x + (k * 8f - 3f) * s, y - 7f * s); lineTo(x + (k * 8f + 1f) * s, y + 6f * s) }
    }

    private fun drumstick(x: Float, y: Float, angle: Float) = turned(angle, x, y) {
        stroke(4.4f, 0xFFF7EEDC) { moveTo(x + 8f, y); lineTo(x + 20f, y) }; dot(x + 20.5f, y - 2f, 2.9f, 0xFFF7EEDC); dot(x + 20.5f, y + 2f, 2.9f, 0xFFF7EEDC)
        path(0xFF9A5218) { moveTo(x + 13f, y + 1f); cubicTo(x + 4f, y - 11f, x - 16f, y - 13f, x - 16f, y + 1f); cubicTo(x - 16f, y + 14f, x + 4f, y + 12f, x + 13f, y + 1f); close() }
        path(0xFFD78B35) { moveTo(x + 12f, y - .5f); cubicTo(x + 4f, y - 11f, x - 15f, y - 12f, x - 15f, y); cubicTo(x - 15f, y + 11f, x + 4f, y + 9f, x + 12f, y - .5f); close() }
        oval(x - 6f, y - 4f, 5f, 2.6f, 0xFFEFB565)
    }

    private fun fish(x: Float, y: Float, edge: Long, face: Long, vein: Long) = turned(-58f, x, y) {
        fun side(color: Long, dy: Float, k: Float) = path(color) { moveTo(x - 20f * k, y + dy); cubicTo(x - 17f * k, y - 12f * k + dy, x + 8f, y - 12f * k + dy, x + 21f * k, y - 5f + dy); cubicTo(x + 22f * k, y + 5f + dy, x - 8f, y + 14f * k + dy, x - 20f * k, y + dy); close() }
        side(edge, 1.6f, 1f); side(face, 0f, .97f)
        for (k in -2..2) stroke(1.5f, vein) { moveTo(x + k * 6.6f - 2f, y - 6.5f); quadTo(x + k * 6.6f + 3f, y, x + k * 6.6f - 2f, y + 6.5f) }
    }

    private fun stick(x: Float, y: Float) {
        fill.color = 0xFFA9661C.toInt(); c.drawRoundRect(RectF(x - 14f, y - 4f, x + 14f, y + 6f), 3f, 3f, fill)
        fill.color = 0xFFE79F3C.toInt(); c.drawRoundRect(RectF(x - 14f, y - 5f, x + 14f, y + 4.4f), 3f, 3f, fill)
        for (i in 0 until 12) dot(x - 12f + rnd.nextInt(24), y - 3.6f + rnd.nextInt(7), .9f, if (i % 2 == 0) 0xFFF9CE7E else 0xFFBF7A27)
    }

    private fun bacon(x: Float, y: Float) = turned(-62f, x, y) {
        for ((w, col) in listOf(8f to 0xFF8F2C1E, 6.4f to 0xFFC65541, 2f to 0xFFF8CDB8)) stroke(w, col) { moveTo(x - 16f, y); cubicTo(x - 11f, y - 5f, x - 6f, y + 5f, x, y); cubicTo(x + 5f, y - 5f, x + 11f, y + 5f, x + 16f, y) }
    }

    private fun egg(x: Float, y: Float, r: Float) {
        blob(x, y + 1f, r, 0xFFD8D2C0); blob(x, y, r * .97f, 0xFFFFFFFA)
        dot(x, y, r * .46f, 0xFFEE9A1A); dot(x, y - .5f, r * .42f, 0xFFFDB82C); dot(x - r * .14f, y - r * .17f, r * .11f, 0xFFFFE9A8)
    }

    private fun shrimp(x: Float, y: Float, r: Float) = turned(x * 11f, x, y) {
        line.color = 0xFFCF5B3E.toInt(); line.strokeWidth = r * .62f; c.drawArc(RectF(x - r * .6f, y - r * .6f, x + r * .6f, y + r * .6f), 20f, 245f, false, line)
        line.color = 0xFFFA9F7E.toInt(); line.strokeWidth = r * .42f; c.drawArc(RectF(x - r * .6f, y - r * .6f, x + r * .6f, y + r * .6f), 20f, 245f, false, line)
    }

    private fun wedge(x: Float, y: Float) {
        path(0xFFAF6E1E) { moveTo(x - 11f, y + 1f); quadTo(x, y - 11f, x + 11f, y + 1f); quadTo(x, y + 8f, x - 11f, y + 1f); close() }
        path(0xFFF4C75C) { moveTo(x - 10f, y); quadTo(x, y - 7f, x + 10f, y); quadTo(x, y + 6f, x - 10f, y); close() }
    }

    private fun potato(x: Float, y: Float) = turned(x * 7, x, y) {
        oval(x, y + 1.2f, 9f, 7.2f, 0xFFC99B3F); oval(x, y, 8.8f, 7f, 0xFFF6DC8C); oval(x - 2.4f, y - 2.2f, 3.6f, 2.2f, 0xFFFDEFBE)
    }

    private fun broccoli(x: Float, y: Float, s: Float) {
        stroke(s * .5f, 0xFFA9CF7C) { moveTo(x, y); lineTo(x + s * .3f, y + s * .95f) }
        for ((a, b) in listOf(-.5f to 0f, .5f to -.05f, 0f to -.5f, 0f to .15f)) dot(x + a * s, y + b * s, s * .5f, 0xFF3F7F35)
        for ((a, b) in listOf(-.5f to -.15f, .4f to -.2f, 0f to -.6f)) dot(x + a * s, y + b * s, s * .26f, 0xFF6AAB4C)
    }

    private fun tomato(x: Float, y: Float, r: Float) { dot(x, y + .7f, r, 0xFFA3231A); dot(x, y, r * .96f, 0xFFE0452F); dot(x - r * .3f, y - r * .35f, r * .24f, 0xFFFFB3A0) }
    private fun cucumber(x: Float, y: Float, r: Float) { dot(x, y, r, 0xFF3F8A3C); dot(x, y, r * .84f, 0xFFD6EDB0); for (i in 0 until 5) turned(i * 72f, x, y) { oval(x + r * .42f, y, r * .16f, r * .08f, 0xFF9CC977) } }
    private fun lemon(x: Float, y: Float, r: Float) { dot(x, y, r, 0xFFEFB91C); dot(x, y, r * .85f, 0xFFFFF7CF); for (i in 0 until 6) turned(i * 60f + 15f, x, y) { path(0xFFFFDC4A) { moveTo(x + r * .1f, y); lineTo(x + r * .72f, y - r * .3f); quadTo(x + r * .84f, y, x + r * .72f, y + r * .3f); close() } } }

    private fun leaf(x: Float, y: Float, s: Float, angle: Float) = turned(angle, x, y) {
        path(0xFF2F7336) { moveTo(x, y); quadTo(x + s * .45f, y - s * .62f, x + s * 1.15f, y); quadTo(x + s * .45f, y + s * .62f, x, y); close() }
        path(0xFF56A04A) { moveTo(x, y); quadTo(x + s * .45f, y - s * .62f, x + s * 1.15f, y); close() }
    }

    private fun dill(x: Float, y: Float, s: Float) = stroke(1.1f, 0xFF4E8F3A) {
        moveTo(x - s, y + s * .4f); lineTo(x + s, y - s * .4f)
        for (k in -1..1) { val a = x + k * s * .5f; val b = y - k * s * .2f; moveTo(a, b); lineTo(a + s * .3f, b - s * .6f); moveTo(a, b); lineTo(a + s * .4f, b + s * .4f) }
    }

    // ---------- Drawing ----------

    private fun dot(x: Float, y: Float, r: Float, color: Long) { fill.color = color.toInt(); c.drawCircle(x, y, r, fill) }
    private fun oval(x: Float, y: Float, rx: Float, ry: Float, color: Long) { fill.color = color.toInt(); c.drawOval(RectF(x - rx, y - ry, x + rx, y + ry), fill) }
    private fun ring(x: Float, y: Float, r: Float, w: Float, color: Long) { line.color = color.toInt(); line.strokeWidth = w; c.drawCircle(x, y, r, line) }
    private fun path(color: Long, build: Path.() -> Unit) { fill.color = color.toInt(); c.drawPath(Path().apply(build), fill) }
    private fun stroke(w: Float, color: Long, build: Path.() -> Unit) { line.color = color.toInt(); line.strokeWidth = w; c.drawPath(Path().apply(build), line) }
    private fun turned(angle: Float, x: Float = 0f, y: Float = 0f, draw: () -> Unit) { c.save(); c.rotate(angle, x, y); draw(); c.restore() }
    private fun bigger(k: Float, draw: () -> Unit) { c.save(); c.scale(k, k); draw(); c.restore() }
    private fun clipped(r: Float, draw: () -> Unit) { c.save(); c.clipPath(Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }); draw(); c.restore() }

    /** A soft, uneven round shape; the same place always gives the same shape. */
    private fun blob(x: Float, y: Float, r: Float, color: Long) {
        val own = Random((x * 31 + y * 17).toLong())
        val n = 9
        val p = List(n) { i -> val a = 2 * PI * i / n; val k = r * (.9f + own.nextFloat() * .16f); (x + k * cos(a).toFloat()) to (y + k * sin(a).toFloat()) }
        path(color) {
            fun mid(i: Int): Pair<Float, Float> { val a = p[i % n]; val b = p[(i + 1) % n]; return (a.first + b.first) / 2 to (a.second + b.second) / 2 }
            moveTo(mid(0).first, mid(0).second)
            for (i in 1..n) quadTo(p[i % n].first, p[i % n].second, mid(i).first, mid(i).second)
            close()
        }
    }

    /** [n] spots evenly spread over a circle (a sunflower's pattern), slightly shaken. */
    private fun clump(x: Float, y: Float, r: Float, n: Int, draw: (Float, Float) -> Unit) {
        for (i in 0 until n) {
            val d = r * kotlin.math.sqrt((i + .5f) / n); val a = i * 2.39996f
            draw(x + d * cos(a) + (rnd.nextFloat() - .5f) * r * .12f, y + d * sin(a) + (rnd.nextFloat() - .5f) * r * .12f)
        }
    }
    private fun scatter(n: Int, r: Float, draw: (Float, Float) -> Unit) = clump(0f, 0f, r, n, draw)
    private fun scatterAt(x: Float, y: Float, n: Int, r: Float, draw: (Float, Float) -> Unit) = clump(x, y, r, n, draw)
    private fun scatterBox(n: Int, rx: Float, ry: Float, draw: (Float, Float) -> Unit) { for (i in 0 until n) draw((rnd.nextFloat() * 2 - 1) * rx, (rnd.nextFloat() * 2 - 1) * ry) }

    private fun shade(color: Long, by: Float): Long {
        fun ch(s: Int): Long { val v = (color shr s) and 0xFF; return (if (by < 0) v * (1 + by) else v + (255 - v) * by).toLong().coerceIn(0, 255) shl s }
        return 0xFF000000 or ch(16) or ch(8) or ch(0)
    }
}
