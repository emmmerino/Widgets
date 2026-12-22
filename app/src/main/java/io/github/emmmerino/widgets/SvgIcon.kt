package io.github.emmmerino.widgets

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The sites' own small icons, sent as SVG in widgets.json so a new game's icon needs no app update.
 * Only what those icons use: svg, g, path, rect, circle and ellipse, with fill, stroke, stroke-width,
 * stroke-linecap, stroke-linejoin and opacity. "currentColor" (and no fill at all) is the given colour.
 */
class SvgIcon private constructor(private val root: Element) {
    fun draw(c: Canvas, box: RectF, color: Int, alpha: Float) {
        val v = root.getAttribute("viewBox").split(" ", ",").mapNotNull { it.toFloatOrNull() }
        if (v.size != 4 || v[2] <= 0 || v[3] <= 0) return
        val k = minOf(box.width() / v[2], box.height() / v[3])
        c.save()
        c.translate(box.centerX() - v[2] * k / 2, box.centerY() - v[3] * k / 2)
        c.scale(k, k)
        c.translate(-v[0], -v[1])
        children(root, c, Style(color, color, null, 1f, alpha).with(root))
        c.restore()
    }

    private fun children(e: Element, c: Canvas, s: Style) {
        for (i in 0 until e.childNodes.length) (e.childNodes.item(i) as? Element)?.let { shape(it, c, s.with(it)) }
    }

    private fun shape(e: Element, c: Canvas, s: Style) {
        fun n(k: String) = e.getAttribute(k).toFloatOrNull() ?: 0f
        val path = when (e.tagName) {
            "g" -> return children(e, c, s)
            "path" -> runCatching { PathParser.createPathFromPathData(e.getAttribute("d")) }.getOrNull() ?: return
            "rect" -> Path().apply { addRoundRect(RectF(n("x"), n("y"), n("x") + n("width"), n("y") + n("height")), n("rx"), n("rx"), Path.Direction.CW) }
            "circle" -> Path().apply { addCircle(n("cx"), n("cy"), n("r"), Path.Direction.CW) }
            "ellipse" -> Path().apply { addOval(RectF(n("cx") - n("rx"), n("cy") - n("ry"), n("cx") + n("rx"), n("cy") + n("ry")), Path.Direction.CW) }
            else -> return
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        s.fill?.let { paint.color = it; paint.alpha = (s.alpha * 255).toInt(); c.drawPath(path, paint) }
        s.stroke?.let {
            paint.style = Paint.Style.STROKE
            paint.color = it; paint.alpha = (s.alpha * 255).toInt()
            paint.strokeWidth = s.width
            if (s.roundCap) paint.strokeCap = Paint.Cap.ROUND
            if (s.roundJoin) paint.strokeJoin = Paint.Join.ROUND
            c.drawPath(path, paint)
        }
    }

    private data class Style(
        val current: Int, val fill: Int?, val stroke: Int?, val width: Float, val alpha: Float,
        val roundCap: Boolean = false, val roundJoin: Boolean = false,
    ) {
        fun with(e: Element): Style {
            fun color(k: String, inherited: Int?): Int? = when (val v = e.getAttribute(k)) {
                "" -> inherited
                "none" -> null
                "currentColor" -> current
                else -> Palette.parseColor(v)?.toInt() ?: inherited
            }
            return copy(
                fill = color("fill", fill), stroke = color("stroke", stroke),
                width = e.getAttribute("stroke-width").toFloatOrNull() ?: width,
                alpha = alpha * (e.getAttribute("opacity").toFloatOrNull() ?: 1f),
                roundCap = if (e.hasAttribute("stroke-linecap")) e.getAttribute("stroke-linecap") == "round" else roundCap,
                roundJoin = if (e.hasAttribute("stroke-linejoin")) e.getAttribute("stroke-linejoin") == "round" else roundJoin,
            )
        }
    }

    companion object {
        /** null if the text isn't an SVG the parser can read: the block is then drawn without its icon. */
        fun of(source: String): SvgIcon? = runCatching {
            SvgIcon(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(source.byteInputStream()).documentElement)
        }.getOrNull()
    }
}
