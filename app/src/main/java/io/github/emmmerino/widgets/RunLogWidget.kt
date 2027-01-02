package io.github.emmmerino.widgets

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.widget.RemoteViews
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
import androidx.glance.appwidget.AndroidRemoteViews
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
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import java.time.LocalDate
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
    // Solid mixes rather than see-through colours: a tinted picture ignores the alpha.
    val bar = mixed(0.30f)
    val track = mixed(0.18f)
    private fun mixed(a: Float): GlanceColor =
        ColorProvider(day = mix(l.muted, l.surface, a), night = mix(d.muted, d.surface, a))
    private fun mix(fg: Long, bg: Long, a: Float): Color {
        val f = Color(fg); val b = Color(bg)
        return Color(b.red + (f.red - b.red) * a, b.green + (f.green - b.green) * a, b.blue + (f.blue - b.blue) * a)
    }
    fun tone(t: Tone, fallback: (Palette) -> Long = { it.ink }) = pick({ p -> p.tone(t, fallback(p)) })
}

private val CONDENSED = FontFamily("sans-serif-condensed")

@Composable
private fun Content(feed: Feed?, chosen: String?) {
    val context = LocalContext.current
    val colors = Colors(feed?.light ?: Brand.light, feed?.dark ?: Brand.dark)
    val spec = feed?.widget(chosen)
    // A run without its effort: the tap opens "How was it?" in the site instead of its start page.
    val ask = (spec?.art?.let { feed?.dated(it) } as? Art.Week)?.ask
    val url = if (!Store.isSetUp(context)) null else if (ask != null) Store.baseUrl(context).trimEnd('/') + ask else Store.appUrl(context)
    val tap: Action = if (url != null) actionStartActivity(siteIntent(context, url))
    else actionStartActivity(Intent(context, MainActivity::class.java))

    val ready = Store.isSetUp(context)
    if (spec?.art != null) {
        Box(GlanceModifier.fillMaxSize().cornerRadius(24.dp).clickable(tap)) {
            ArtImage(spec, if (ready) feed.dated(spec.art) else spec.art, feed, tag = if (ready) null else if (Store.wasSetUp(context)) widgetBrand.widgetConnect else widgetBrand.example)
        }
        return
    }

    // A soft gradient card (res/drawable/widget_bg.xml, light and dark), like run-log's cards.
    Box(
        modifier = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).cornerRadius(24.dp)
            .padding(horizontal = PAD_H, vertical = PAD_V).clickable(tap),
    ) {
        when {
            spec == null -> Message(if (Store.isSetUp(context)) widgetBrand.widgetWaiting else widgetBrand.widgetConnect, colors)
            // Until it is connected the widget shows example data, marked as such.
            else -> Widget(spec, if (Store.isSetUp(context)) feed.updatedLabel() else widgetBrand.example, colors)
        }
    }
}

/** The widget as one picture (ArtPainter), in light and in dark; the launcher shows the right one. */
@Composable
private fun ArtImage(spec: WidgetSpec, art: Art, feed: Feed, tag: String?) {
    val context = LocalContext.current
    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    val screen = context.resources.displayMetrics
    // Android refuses a widget whose pictures take more than 1.5 screens of memory in all: that is two
    // modes, for both portrait and landscape. A very large widget is drawn a little coarser instead.
    val most = 0.3f * screen.widthPixels * screen.heightPixels
    val scale = minOf(screen.density, kotlin.math.sqrt(most / (w * h).coerceAtLeast(1f)))
    val fonts = ArtFonts(
        font(context, R.font.archivo), font(context, R.font.figtree), font(context, R.font.quicksand_bold),
        font(context, R.font.bricolage_extrabold), font(context, R.font.sora), font(context, R.font.inter),
    )
    val views = RemoteViews(context.packageName, R.layout.widget_art)
    val said = if (art is Art.Menu) art.spoken(LocalDate.now()) else spec.spoken()
    var places = emptyList<Place>()
    // Night glass is dark in both modes.
    val glass = art is Art.Week && art.glass
    for ((id, mode) in listOf(R.id.art_day to false, R.id.art_night to true)) {
        val night = mode || glass
        val painter = ArtPainter(fonts, if (night) feed.dark else feed.light, night, w, h, tag)
        views.setImageViewBitmap(id, painter.draw(art, scale))
        places = painter.places
        views.setContentDescription(id, said)
    }
    AndroidRemoteViews(views, GlanceModifier.fillMaxSize())
    if (tag == null) DayTaps(places)
}

/** See-through buttons over the picture: a tap on a day opens the site where that day's dinner is chosen. */
@Composable
private fun DayTaps(places: List<Place>) {
    val context = LocalContext.current
    val site = Store.appUrl(context) ?: return
    for (p in places) {
        val open = siteIntent(context, "$site&day=${p.meal.date ?: continue}")
        Box(GlanceModifier.padding(start = p.left.dp, top = p.top.dp)) {
            Box(
                GlanceModifier.size(p.width.dp, p.height.dp).clickable(actionStartActivity(open))
                    .semantics { contentDescription = "${p.meal.weekday}: ${p.meal.title}" },
            ) {}
        }
    }
}

private fun font(context: Context, id: Int): Typeface = ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT_BOLD

/** What a screen reader says for the picture: the title and the same numbers as in the blocks. */
private fun WidgetSpec.spoken(): String = (listOf(title) + blocks.mapNotNull {
    when (it) {
        is Block.Stat -> listOfNotNull(it.text, it.unit, it.label, it.sub).joinToString(" ")
        is Block.Compare -> listOfNotNull(it.label, it.text, it.unit, it.referenceLabel, it.referenceText).joinToString(" ")
        is Block.Text -> it.text
        is Block.Bars -> null
    }
}).joinToString(". ")

private val PAD_H = 16.dp
private val PAD_V = 14.dp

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
    val large = size.width >= 300.dp && size.height >= 150.dp
    val inner = size.height - PAD_V * 2
    val numberSize = if (large) 40.sp else if (inner < 54.dp) 28.sp else 32.sp

    // Height budget, so the bars can fill exactly what is left.
    val numberH = if (large) 68.dp else if (inner < 54.dp) 44.dp else 52.dp
    // A one-row-high widget has no room for the title: just the numbers.
    val headerH = if (inner >= numberH + 26.dp) 26.dp else 0.dp
    var left = inner - headerH
    val rows: List<List<Block>> = when {
        numbers.isEmpty() -> emptyList()
        wide -> listOf(numbers.take(3))
        else -> numbers.map { listOf(it) }
    }.let { all -> all.take(maxOf(1, (left / numberH).toInt())) }
    left -= numberH * rows.size

    Column(GlanceModifier.fillMaxSize()) {
        if (headerH > 0.dp) Header(spec.title, updated.takeIf { size.width >= 200.dp }, colors, headerH)
        rows.forEach { row ->
            Row(GlanceModifier.fillMaxWidth().height(numberH), verticalAlignment = Alignment.CenterVertically) {
                row.forEachIndexed { i, b ->
                    if (i > 0) Spacer(GlanceModifier.width(14.dp))
                    val boxW = (size.width - PAD_H * 2 - 14.dp * (row.size - 1)) / row.size
                    Box(GlanceModifier.defaultWeight()) {
                        when (b) {
                            is Block.Stat -> Stat(b, colors, numberSize)
                            is Block.Compare -> Compare(b, colors, numberSize, large, boxW)
                            else -> {}
                        }
                    }
                }
            }
        }
        if (bars != null && left >= 34.dp) {
            Bars(bars, colors, size.width - PAD_H * 2, left)
        } else if (texts.isNotEmpty() && left >= 18.dp) {
            texts.take(maxOf(1, (left / 18.dp).toInt())).forEach {
                Text(it.text, maxLines = 1, style = TextStyle(color = colors.tone(it.tone) { p -> p.muted }, fontSize = 12.sp))
            }
        }
    }
}

@Composable
private fun Header(title: String, updated: String?, colors: Colors, height: Dp) {
    Row(GlanceModifier.fillMaxWidth().height(height), verticalAlignment = Alignment.Top) {
        Image(
            ImageProvider(R.drawable.dot), null, GlanceModifier.padding(top = 5.dp).width(7.dp).height(12.dp),
            colorFilter = ColorFilter.tint(colors.tone(Tone.ACCENT)),
        )
        Spacer(GlanceModifier.width(7.dp))
        Text(
            title, modifier = GlanceModifier.defaultWeight(), maxLines = 1,
            style = TextStyle(color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        )
        if (updated != null) Text(updated, maxLines = 1, style = TextStyle(color = colors.muted, fontSize = 11.sp))
    }
}

@Composable
private fun Caption(text: String, colors: Colors) {
    Text(text, maxLines = 1, style = TextStyle(color = colors.muted, fontSize = 12.sp))
}

@Composable
private fun BigNumber(text: String, unit: String?, color: GlanceColor, colors: Colors, size: TextUnit) {
    Row(verticalAlignment = Alignment.Bottom) {
        NumberImage(text, color, size)
        if (!unit.isNullOrBlank()) {
            Text(
                " $unit", modifier = GlanceModifier.padding(bottom = 2.dp), maxLines = 1,
                style = TextStyle(color = colors.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Composable
private fun Stat(b: Block.Stat, colors: Colors, size: TextUnit) {
    Column {
        BigNumber(b.text, b.unit, colors.tone(b.tone), colors, size)
        Spacer(GlanceModifier.height(3.dp))
        Caption(listOfNotNull(b.label.takeIf { it.isNotBlank() }, b.sub).joinToString(" · "), colors)
    }
}

/**
 * The number with a ring that fills up toward the reference (e.g. a usual week). Large widgets
 * also say the reference in words; small ones keep a plain ring and leave out the unit if tight.
 */
@Composable
private fun Compare(b: Block.Compare, colors: Colors, size: TextUnit, large: Boolean, boxW: Dp) {
    val ringSize = if (large) 52.dp else 34.dp
    val ring = b.ratio != null && boxW >= ringSize + 60.dp
    val room = boxW - if (ring) ringSize + 10.dp else 0.dp
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (ring) {
            Ring(b.ratio!!, colors.tone(if (b.tone == Tone.NONE) Tone.ACCENT else b.tone), colors, ringSize, showPercent = large)
            Spacer(GlanceModifier.width(10.dp))
        }
        Column(GlanceModifier.defaultWeight()) {
            BigNumber(b.text, b.unit.takeIf { room >= 76.dp }, colors.tone(b.tone), colors, size)
            Spacer(GlanceModifier.height(3.dp))
            Caption(b.label, colors)
            val ref = listOfNotNull(b.referenceText.takeIf { it.isNotBlank() }, b.referenceLabel).joinToString(" ")
            if (large && ref.isNotBlank()) {
                Text(ref, maxLines = 1, style = TextStyle(color = colors.dim, fontSize = 10.sp))
            }
        }
    }
}

@Composable
private fun Ring(ratio: Double, color: GlanceColor, colors: Colors, size: Dp, showPercent: Boolean) {
    val context = LocalContext.current
    val d = context.resources.displayMetrics.density
    val px = (size.value * d).toInt()
    val stroke = size.value * d * 0.13f
    val full = ringBitmap(px, stroke, 1f)
    val part = ringBitmap(px, stroke, ratio.toFloat().coerceIn(0f, 1f))
    Box(GlanceModifier.width(size).height(size), contentAlignment = Alignment.Center) {
        Image(ImageProvider(full), null, GlanceModifier.width(size).height(size), colorFilter = ColorFilter.tint(colors.track))
        Image(ImageProvider(part), null, GlanceModifier.width(size).height(size), colorFilter = ColorFilter.tint(color))
        if (showPercent) Text(
            "${Math.round(ratio * 100)}%", maxLines = 1,
            style = TextStyle(color = colors.ink, fontSize = if (size >= 50.dp) 12.sp else 11.sp, fontWeight = FontWeight.Bold),
        )
    }
}

/**
 * The bars, drawn as pictures so they can have round ends: one for the ordinary days, one for the
 * highlighted day, each tinted, so light and dark mode still work. A day with 0 is a small dot.
 */
@Composable
private fun Bars(b: Block.Bars, colors: Colors, width: Dp, height: Dp) {
    val context = LocalContext.current
    val d = context.resources.displayMetrics.density
    val values = b.values.takeLast(14)
    val start = b.values.size - values.size
    val labels = b.labels.drop(start).take(values.size)
    val highlight = b.highlight?.minus(start)
    // A Glance row holds at most 10 children, so more than 10 days go without labels.
    val labelH = if (labels.isNotEmpty() && labels.size <= 10 && height >= 50.dp) 16.dp else 0.dp
    val gap = 8.dp
    val area = height - labelH - gap
    val w = (width.value * d).toInt()
    val h = (area.value * d).toInt()
    if (w <= 0 || h <= 0) return
    val hi = colors.tone(if (b.tone == Tone.NONE) Tone.ACCENT else b.tone)

    Column(GlanceModifier.fillMaxWidth()) {
        Spacer(GlanceModifier.height(gap))
        Box(GlanceModifier.fillMaxWidth().height(area)) {
            Image(ImageProvider(barsBitmap(values, w, h, d) { it != highlight }), null, GlanceModifier.fillMaxWidth().height(area), colorFilter = ColorFilter.tint(colors.bar))
            if (highlight != null && highlight in values.indices) {
                Image(ImageProvider(barsBitmap(values, w, h, d) { it == highlight }), null, GlanceModifier.fillMaxWidth().height(area), colorFilter = ColorFilter.tint(hi))
            }
        }
        if (labelH > 0.dp) {
            Row(GlanceModifier.fillMaxWidth().height(labelH), verticalAlignment = Alignment.Bottom) {
                labels.forEachIndexed { i, l ->
                    Text(
                        l, modifier = GlanceModifier.defaultWeight(), maxLines = 1,
                        style = TextStyle(
                            color = if (i == highlight) colors.ink else colors.muted, fontSize = 10.sp, textAlign = TextAlign.Center,
                            fontWeight = if (i == highlight) FontWeight.Bold else FontWeight.Normal,
                        ),
                    )
                }
            }
        }
    }
}

private fun barsBitmap(values: List<Double>, w: Int, h: Int, density: Float, include: (Int) -> Boolean): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    val n = values.size.coerceAtLeast(1)
    val slot = w.toFloat() / n
    // Slimmer bars when the space is low, so a quiet day stays a small dot.
    val barW = minOf(slot * 0.5f, 16f * density, h * 0.3f)
    val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    values.forEachIndexed { i, v ->
        if (!include(i)) return@forEachIndexed
        val bh = maxOf(barW, (h * (v / max)).toFloat())
        val cx = slot * i + slot / 2
        c.drawRoundRect(cx - barW / 2, h - bh, cx + barW / 2, h.toFloat(), barW / 2, barW / 2, paint)
    }
    return bmp
}

private fun ringBitmap(px: Int, stroke: Float, fraction: Float): Bitmap {
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    if (fraction <= 0f) return bmp
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    val r = android.graphics.RectF(stroke / 2, stroke / 2, px - stroke / 2, px - stroke / 2)
    Canvas(bmp).drawArc(r, -90f, 360f * fraction, false, paint)
    return bmp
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
    val pad = density.toInt()
    val w = maxOf(1, kotlin.math.ceil(paint.measureText(text)).toInt() + pad)
    val h = maxOf(1, -bounds.top + maxOf(0, bounds.bottom) + pad * 2)
    val top = (-bounds.top + pad).toFloat()
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { Canvas(it).drawText(text, 0f, top, paint) }
}
