package io.github.emmmerino.widgets

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.preferencesOf
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.compose
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/**
 * Draws the widget with the example data at common home-screen sizes, light and dark, into
 * PNGs that GitHub Actions attaches to the build ("widget-previews"), so the look can be
 * checked without a phone.
 */
@RunWith(AndroidJUnit4::class)
class WidgetScreenshots {
    private val sizes = listOf(
        "2x1" to DpSize(150.dp, 70.dp),
        "2x2" to DpSize(150.dp, 150.dp),
        "3x2" to DpSize(240.dp, 150.dp),
        "4x2" to DpSize(330.dp, 150.dp),
        "4x1" to DpSize(330.dp, 80.dp),
        "4x2-tall" to DpSize(358.dp, 192.dp),
        "4x3" to DpSize(330.dp, 230.dp),
        "4x5" to DpSize(360.dp, 420.dp),
    )

    @OptIn(ExperimentalGlanceApi::class)
    @Test
    fun render() = runBlocking {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        Store.save(base, "https://run-log.example", "test-key")
        // Every widget in the example data.
        val ids = Store.feed(base).value!!.widgets.map { it.id }
        val out = File(base.getExternalFilesDir(null), "previews").apply { mkdirs() }
        for (night in listOf(false, true)) {
            val ctx = themed(base, night)
            for ((id, name, size) in ids.flatMap { id -> sizes.map { Triple(id, it.first, it.second) } }) {
                val rv = RunLogWidget().compose(ctx, size = size, state = preferencesOf(RunLogWidget.WIDGET_ID to id))
                val bmp = withContext(Dispatchers.Main) {
                    val d = ctx.resources.displayMetrics.density
                    val w = (size.width.value * d).toInt()
                    val h = (size.height.value * d).toInt()
                    val pad = (16 * d).toInt()
                    val frame = FrameLayout(ctx)
                    val view = rv.apply(ctx, frame)
                    frame.addView(view, FrameLayout.LayoutParams(w, h))
                    frame.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    frame.layout(0, 0, w, h)
                    if (Brand.widget?.daily == true) checkDayTaps(frame, size, d)
                    Bitmap.createBitmap(w + pad * 2, h + pad * 2, Bitmap.Config.ARGB_8888).also {
                        val c = Canvas(it)
                        c.drawColor(if (night) 0xFF3A4048.toInt() else 0xFFB8C4CF.toInt()) // stand-in wallpaper
                        c.translate(pad.toFloat(), pad.toFloat())
                        frame.draw(c)
                    }
                }
                File(out, "${if (night) "dark" else "light"}-$id-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    /** Every day drawn in the widget has its button right on top of it. */
    private fun checkDayTaps(frame: View, size: DpSize, density: Float) {
        // The example says it is an example and has no buttons: the made-up key must still be there.
        assertTrue("The app has dropped the test's key (did it reach the site?)", Store.isSetUp(frame.context))
        val menu = Store.feed(frame.context).value!!.widgets.first().art as Art.Menu
        val face = Typeface.DEFAULT
        val painter = ArtPainter(ArtFonts(face, face, face, face), Brand.light, false, size.width.value, size.height.value)
        painter.draw(menu, 1f)
        val buttons = ArrayList<Rect>()
        fun look(v: View, x: Int, y: Int) {
            if (v.hasOnClickListeners()) buttons += Rect(x, y, x + v.width, y + v.height)
            if (v is ViewGroup) for (i in 0 until v.childCount) v.getChildAt(i).let { look(it, x + it.left, y + it.top) }
        }
        look(frame, 0, 0)
        for (p in painter.places) {
            val want = listOf(p.left, p.top, p.left + p.width, p.top + p.height).map { it * density }
            assertTrue("No button on ${p.meal.weekday} $want at $size: $buttons", buttons.any { b ->
                listOf(b.left, b.top, b.right, b.bottom).zip(want).all { (got, w) -> abs(got - w) <= 2 * density }
            })
        }
        assertTrue("Only ${painter.places.size} days at $size", painter.places.size >= if (size.width >= 220.dp && size.height >= 100.dp) 7 else 1)
    }

    private fun themed(base: Context, night: Boolean): Context {
        val conf = Configuration(base.resources.configuration)
        conf.uiMode = (conf.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        return base.createConfigurationContext(conf)
    }
}
