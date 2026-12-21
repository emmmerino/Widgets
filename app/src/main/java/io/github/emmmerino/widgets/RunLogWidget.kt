package io.github.emmmerino.widgets

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColor

class RunLogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = RunLogWidget()
}

/**
 * One generic widget: it draws whichever widget from widgets.json it was set to show
 * (ConfigureActivity), in run-log's colours, light or dark with the phone.
 */
class RunLogWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val feedFlow = Store.feed(context)
        provideContent {
            val feed by feedFlow.collectAsState()
            val chosen = currentState<Preferences>()[WIDGET_ID]
            Content(feed, chosen)
        }
    }

    companion object {
        val WIDGET_ID = stringPreferencesKey("widgetId")
    }
}

/** Colours that follow the phone's light/dark mode, like the run-log app. */
private class Colors(light: Palette, dark: Palette) {
    private val l = light; private val d = dark
    fun pick(f: (Palette) -> Long, alpha: Float = 1f): GlanceColor =
        ColorProvider(day = Color(f(l)).copy(alpha = alpha), night = Color(f(d)).copy(alpha = alpha))
    val surface = pick({ it.surface })
    val sunk = pick({ it.sunk })
    val ink = pick({ it.ink })
    val muted = pick({ it.muted })
    val dim = pick({ it.muted }, 0.45f)
    fun tone(t: Tone, fallback: (Palette) -> Long = { it.ink }) = pick({ p -> p.tone(t, fallback(p)) })
}

private val CONDENSED = FontFamily("sans-serif-condensed")

@Composable
private fun Content(feed: Feed?, chosen: String?) {
    val context = LocalContext.current
    val colors = Colors(feed?.light ?: Palette.LIGHT, feed?.dark ?: Palette.DARK)
    val url = if (Store.isSetUp(context)) Store.appUrl(context) else null
    val tap: Action = if (url != null) actionStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    else actionStartActivity(Intent(context, MainActivity::class.java))
    val spec = feed?.widget(chosen)

    Box(
        modifier = GlanceModifier.fillMaxSize().background(colors.surface).cornerRadius(20.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp).clickable(tap),
    ) {
        when {
            spec == null -> Message(if (Store.isSetUp(context)) "Waiting for run-log…" else "Tap to connect to run-log", colors)
            // Until it is connected the widget shows example data, marked as such.
            else -> Widget(spec, if (Store.isSetUp(context)) feed.updatedLabel() else "EXAMPLE", colors)
        }
    }
}

@Composable
private fun Message(text: String, colors: Colors) {
    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, style = TextStyle(color = colors.muted, fontSize = 13.sp, textAlign = TextAlign.Center))
    }
}

@Composable
private fun Widget(spec: WidgetSpec, updated: String?, colors: Colors) {
    val size = LocalSize.current
    val numbers = spec.blocks.filter { it is Block.Stat || it is Block.Compare }
    val bars = spec.blocks.filterIsInstance<Block.Bars>().firstOrNull()
    val texts = spec.blocks.filterIsInstance<Block.Text>()
    val wide = size.width >= 220.dp
    val big = if (size.width >= 300.dp && size.height >= 150.dp) 34.sp else 28.sp

    // Height budget, so the bars can fill exactly what is left.
    val inner = size.height - 24.dp
    val numberH = if (big == 34.sp) 64.dp else 58.dp
    // A one-row-high widget has no room for the title: just the numbers.
    val headerH = if (inner >= numberH + 22.dp) 22.dp else 0.dp
    var left = inner - headerH
    val rows: List<List<Block>> = when {
        numbers.isEmpty() -> emptyList()
        wide -> listOf(numbers.take(3))
        else -> numbers.map { listOf(it) }
    }.let { all ->
        val fit = maxOf(1, (left / numberH).toInt())
        all.take(fit)
    }
    left -= numberH * rows.size

    Column(GlanceModifier.fillMaxSize()) {
        if (headerH > 0.dp) Row(GlanceModifier.fillMaxWidth().height(headerH), verticalAlignment = Alignment.Top) {
            Text(
                spec.title.uppercase(), modifier = GlanceModifier.defaultWeight(), maxLines = 1,
                style = TextStyle(color = colors.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = CONDENSED),
            )
            if (updated != null) Text(updated, maxLines = 1, style = TextStyle(color = colors.dim, fontSize = 11.sp))
        }
        rows.forEach { row ->
            Row(GlanceModifier.fillMaxWidth().height(numberH), verticalAlignment = Alignment.Top) {
                row.forEachIndexed { i, b ->
                    if (i > 0) Spacer(GlanceModifier.width(12.dp))
                    Box(GlanceModifier.defaultWeight()) {
                        when (b) {
                            is Block.Stat -> Stat(b, colors, big)
                            is Block.Compare -> Compare(b, colors, big)
                            else -> {}
                        }
                    }
                }
            }
        }
        if (bars != null && left >= 36.dp) {
            Bars(bars, colors, left)
        } else if (texts.isNotEmpty() && left >= 18.dp) {
            texts.take(maxOf(1, (left / 18.dp).toInt())).forEach {
                Text(it.text, maxLines = 1, style = TextStyle(color = colors.tone(it.tone) { p -> p.muted }, fontSize = 12.sp))
            }
        }
    }
}

@Composable
private fun Label(text: String, colors: Colors) {
    Text(text, maxLines = 1, style = TextStyle(color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium))
}

@Composable
private fun BigNumber(text: String, unit: String?, color: GlanceColor, colors: Colors, size: TextUnit) {
    Row(verticalAlignment = Alignment.Bottom) {
        NumberImage(text, color, size)
        if (!unit.isNullOrBlank()) {
            Text(
                " $unit", modifier = GlanceModifier.padding(bottom = 3.dp), maxLines = 1,
                style = TextStyle(color = colors.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Composable
private fun Stat(b: Block.Stat, colors: Colors, size: TextUnit) {
    Column {
        Label(b.label, colors)
        BigNumber(b.text, b.unit, colors.tone(b.tone), colors, size)
        if (!b.sub.isNullOrBlank()) Text(b.sub, maxLines = 1, style = TextStyle(color = colors.muted, fontSize = 11.sp))
    }
}

@Composable
private fun Compare(b: Block.Compare, colors: Colors, size: TextUnit) {
    Column(GlanceModifier.fillMaxWidth()) {
        Label(b.label, colors)
        BigNumber(b.text, b.unit, colors.tone(b.tone), colors, size)
        if (b.ratio != null) {
            LinearProgressIndicator(
                progress = b.ratio.toFloat().coerceIn(0f, 1f),
                modifier = GlanceModifier.fillMaxWidth().height(5.dp).cornerRadius(3.dp),
                color = colors.tone(if (b.tone == Tone.NONE) Tone.ACCENT else b.tone),
                backgroundColor = colors.sunk,
            )
            Spacer(GlanceModifier.height(3.dp))
        }
        val ref = listOfNotNull(b.referenceText.takeIf { it.isNotBlank() }, b.referenceLabel).joinToString(" ")
        if (ref.isNotBlank()) Text("of $ref", maxLines = 1, style = TextStyle(color = colors.muted, fontSize = 11.sp))
    }
}

@Composable
private fun Bars(b: Block.Bars, colors: Colors, height: Dp) {
    // A Glance row holds at most 10 children: show the most recent ten.
    val start = maxOf(0, b.values.size - 10)
    val values = b.values.drop(start)
    val labels = b.labels.drop(start)
    val highlight = b.highlight?.minus(start)
    val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    // Short on room: leave out the bars' title so the bars themselves stay readable.
    val title = b.label?.takeIf { height >= 60.dp }?.let { if (b.unit.isNullOrBlank()) it else "$it · ${b.unit}" }
    val labelH = if (labels.isNotEmpty()) 14.dp else 0.dp
    val titleH = if (title != null) 16.dp else 0.dp
    val area = height - labelH - titleH - 6.dp
    val hi = colors.tone(if (b.tone == Tone.NONE) Tone.ACCENT else b.tone)

    Column(GlanceModifier.fillMaxWidth()) {
        Spacer(GlanceModifier.height(6.dp))
        if (title != null) Text(title, modifier = GlanceModifier.height(titleH), maxLines = 1, style = TextStyle(color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium))
        Row(GlanceModifier.fillMaxWidth().height(area + labelH), verticalAlignment = Alignment.Bottom) {
            values.forEachIndexed { i, v ->
                Column(
                    GlanceModifier.defaultWeight().padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val h = maxOf(2.dp, area * (v / max).toFloat())
                    Box(GlanceModifier.fillMaxWidth().height(h).cornerRadius(3.dp).background(if (i == highlight) hi else colors.dim)) {}
                    if (labels.isNotEmpty()) {
                        Text(
                            labels.getOrElse(i) { "" }, modifier = GlanceModifier.height(labelH), maxLines = 1,
                            style = TextStyle(color = if (i == highlight) colors.ink else colors.muted, fontSize = 10.sp, textAlign = TextAlign.Center),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Home-screen widgets can only use the phone's own fonts, so the big numbers are drawn
 * in run-log's Barlow Condensed as a picture, then tinted (that keeps light/dark working).
 */
@Composable
private fun NumberImage(text: String, color: GlanceColor, size: TextUnit) {
    val context = LocalContext.current
    val bmp = numberBitmap(context, text, size.value)
    val density = context.resources.displayMetrics.density
    Image(
        provider = ImageProvider(bmp),
        contentDescription = text,
        modifier = GlanceModifier.width((bmp.width / density).dp).height((bmp.height / density).dp),
        colorFilter = ColorFilter.tint(color),
    )
}

private fun numberBitmap(context: Context, text: String, sizeSp: Float): Bitmap {
    val density = context.resources.displayMetrics.density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, R.font.barlow_condensed_semibold)
        textSize = sizeSp * density
        this.color = android.graphics.Color.WHITE
        isSubpixelText = true
    }
    // Tight around the glyphs, with the baseline at the bottom: digits have no descenders,
    // so the number sits on the same line as the unit next to it.
    val bounds = android.graphics.Rect().also { paint.getTextBounds(text, 0, text.length, it) }
    val pad = (density).toInt()
    val w = maxOf(1, kotlin.math.ceil(paint.measureText(text)).toInt() + pad)
    val h = maxOf(1, -bounds.top + maxOf(0, bounds.bottom) + pad * 2)
    val top = (-bounds.top + pad).toFloat()
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { Canvas(it).drawText(text, 0f, top, paint) }
}
