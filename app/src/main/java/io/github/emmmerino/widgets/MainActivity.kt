package io.github.emmmerino.widgets

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    private val linkMessage = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleSetupLink(intent)
        if (Build.VERSION.SDK_INT >= 33) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { RunLogTheme { Screen(linkMessage.value) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleSetupLink(intent)
    }

    /**
     * <setup scheme>://setup?url=...&key=... from the site: runlogwidgets:// from run-log's Connect button,
     * or key only in an app without manual setup, which also puts a widget on the home screen right away
     * when there is none yet.
     */
    private fun handleSetupLink(intent: Intent?) {
        if (Brand.widget == null) return
        val data = intent?.data ?: return
        if (data.scheme != BuildConfig.SETUP_SCHEME || data.host != "setup") return
        val url = data.getQueryParameter("url")?.takeIf { it.isNotBlank() } ?: BuildConfig.SITE_URL.takeIf { !widgetBrand.manualSetup }
        val key = data.getQueryParameter("key")
        if (url.isNullOrBlank() || key.isNullOrBlank()) {
            linkMessage.value = widgetBrand.linkMissing
            return
        }
        Store.save(this, url, key)
        linkMessage.value = widgetBrand.connected(Store.baseUrl(this))
        RefreshWorker.now(this)
        if (!widgetBrand.manualSetup) {
            val awm = AppWidgetManager.getInstance(this)
            val placed = awm.getAppWidgetIds(ComponentName(this, RunLogWidgetReceiver::class.java)).isNotEmpty()
            if (!placed && awm.isRequestPinAppWidgetSupported) {
                awm.requestPinAppWidget(ComponentName(this, RunLogWidgetReceiver::class.java), null, null)
            }
        }
    }
}

@Composable
private fun Screen(linkMessage: String?) {
    val context = LocalContext.current

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(Brand.title, style = MaterialTheme.typography.headlineMedium)
        if (linkMessage != null) Text(linkMessage, color = MaterialTheme.colorScheme.primary)

        Button(onClick = { context.startActivity(siteIntent(context)) }) { Text(Brand.openSite) }

        if (Brand.widget != null) WidgetSections(linkMessage)
        UpdateSection()
    }
}

/** The widget: its connection to the site, and what it can show. */
@Composable
private fun WidgetSections(linkMessage: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feed by Store.feed(context).collectAsState()
    val status by Store.status(context).collectAsState()
    var url by remember(linkMessage) { mutableStateOf(Store.baseUrl(context)) }
    var key by remember(linkMessage) { mutableStateOf(Store.key(context)) }

    fun fetch() = scope.launch {
        Store.refresh(context)
        RunLogWidget().updateAll(context)
    }
    LaunchedEffect(linkMessage) { if (Store.isSetUp(context)) fetch() }

    Section(widgetBrand.siteName) {
        Text(widgetBrand.connectHelp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        if (widgetBrand.manualSetup) OutlinedTextField(
            url, { url = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        if (widgetBrand.manualSetup) OutlinedTextField(
            key, { key = it }, label = { Text("WIDGET_KEY") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
        )
        Spacer(Modifier.height(10.dp))
        Button(onClick = { Store.save(context, url, key); url = Store.baseUrl(context); fetch() }, enabled = !status.loading) {
            Text(if (status.loading) widgetBrand.fetching else widgetBrand.saveAndFetch)
        }
        Spacer(Modifier.height(6.dp))
        val okText = if (status.lastOk > 0) widgetBrand.lastFetched(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(status.lastOk))) else widgetBrand.notFetched
        Text(okText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        status.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }

    Section(widgetBrand.widgets) {
        val widgets = feed?.widgets.orEmpty()
        if (widgets.isEmpty()) {
            Text(widgetBrand.noWidgets, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        widgets.forEach { w ->
            Spacer(Modifier.height(8.dp))
            Text(w.title, style = MaterialTheme.typography.labelLarge)
            Text(w.blocks.joinToString(" · ") { it.summary() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            widgetBrand.addHelp,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val awm = AppWidgetManager.getInstance(context)
        if (awm.isRequestPinAppWidgetSupported) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { awm.requestPinAppWidget(ComponentName(context, RunLogWidgetReceiver::class.java), null, null) }) {
                Text(widgetBrand.addToHome)
            }
        }
    }
}

@Composable
private fun UpdateSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<Updater.Release?>(null) }
    var checked by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { release = Updater.latest(); checked = true }

    Section(Brand.version) {
        Text(Brand.youHave(BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
        val r = release
        when {
            !checked -> Text(Brand.checking, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r == null -> Text(Brand.noGithub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.build <= Updater.currentBuild -> Text(Brand.upToDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                Text(Brand.isOut(r.name), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                if (r.notes.isNotBlank()) Text(r.notes.take(400), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = progress == null, onClick = {
                        if (!Updater.canInstall(context)) { Updater.openInstallPermission(context); return@Button }
                        error = null
                        progress = 0f
                        scope.launch {
                            runCatching { Updater.downloadAndInstall(context, r) { progress = it } }
                                .onFailure { error = it.message ?: Brand.downloadFailed }
                            progress = null
                        }
                    }) { Text(if (Updater.canInstall(context)) Brand.installUpdate else Brand.allowInstalls) }
                }
                progress?.let { Spacer(Modifier.height(8.dp)); LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

fun Block.summary(): String = when (this) {
    is Block.Stat -> "${label}: $text${unit?.let { " $it" } ?: ""}"
    is Block.Compare -> "${label}: $text of $referenceText${unit?.let { " $it" } ?: ""}"
    is Block.Bars -> label ?: "bars"
    is Block.Text -> text
}
