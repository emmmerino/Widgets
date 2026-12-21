package io.github.emmmerino.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Opens when a widget is placed (or via its Settings): pick which widget from widgets.json it shows. */
class ConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        // Backing out still keeps the widget; it then shows the first one.
        setResult(RESULT_OK, result)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        setContent {
            RunLogTheme {
                val feed by Store.feed(this).collectAsState()
                LaunchedEffect(Unit) { if (feed == null) Store.refresh(this@ConfigureActivity) }
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Show in this widget", style = MaterialTheme.typography.headlineMedium)
                    val widgets = feed?.widgets.orEmpty()
                    if (widgets.isEmpty()) {
                        Text(
                            if (Store.isSetUp(this@ConfigureActivity)) "Fetching from run-log…" else "Connect to run-log in the Run Log Widgets app first. The widget will show the first one meanwhile.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    widgets.forEach { w ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
                                .clickable { choose(appWidgetId, w.id, result) }.padding(16.dp),
                        ) {
                            Text(w.title, style = MaterialTheme.typography.titleMedium)
                            Text(w.blocks.joinToString(" · ") { it.summary() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    private fun choose(appWidgetId: Int, id: String, result: Intent) {
        lifecycleScope.launch {
            val glanceId = GlanceAppWidgetManager(this@ConfigureActivity).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@ConfigureActivity, glanceId) { it[RunLogWidget.WIDGET_ID] = id }
            RunLogWidget().update(this@ConfigureActivity, glanceId)
            setResult(RESULT_OK, result)
            finish()
        }
    }
}
