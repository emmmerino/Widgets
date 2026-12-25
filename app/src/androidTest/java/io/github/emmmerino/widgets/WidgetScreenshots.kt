package io.github.emmmerino.widgets

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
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
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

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

    private fun themed(base: Context, night: Boolean): Context {
        val conf = Configuration(base.resources.configuration)
        conf.uiMode = (conf.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        return base.createConfigurationContext(conf)
    }
}
