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

    /** runlogwidgets://setup?url=...&key=... from run-log's /widgets/setup page. */
    private fun handleSetupLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "runlogwidgets" || data.host != "setup") return
        val url = data.getQueryParameter("url")
        val key = data.getQueryParameter("key")
        if (url.isNullOrBlank() || key.isNullOrBlank()) {
            linkMessage.value = "The link was missing the address or the key."
            return
        }
        Store.save(this, url, key)
        linkMessage.value = "Connected to ${Store.baseUrl(this)}"
        RefreshWorker.now(this)
    }
}

@Composable
private fun Screen(linkMessage: String?) {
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

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Run Log Widgets", style = MaterialTheme.typography.headlineMedium)
        if (linkMessage != null) Text(linkMessage, color = MaterialTheme.colorScheme.primary)

        Section("run-log") {
            Text(
                "Easiest: open run-log on this phone, go to /widgets/setup and tap Connect widgets. Or fill in the address and key here.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                url, { url = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            OutlinedTextField(
                key, { key = it }, label = { Text("WIDGET_KEY") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = { Store.save(context, url, key); url = Store.baseUrl(context); fetch() }, enabled = !status.loading) {
                Text(if (status.loading) "Fetching…" else "Save and fetch")
            }
            Spacer(Modifier.height(6.dp))
            val okText = if (status.lastOk > 0) "Last fetched " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(status.lastOk)) else "Not fetched yet"
            Text(okText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            status.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }

        Section("Widgets") {
            val widgets = feed?.widgets.orEmpty()
            if (widgets.isEmpty()) {
                Text("None yet: they show up here once run-log answers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            widgets.forEach { w ->
                Spacer(Modifier.height(8.dp))
                Text(w.title, style = MaterialTheme.typography.labelLarge)
                Text(w.blocks.joinToString(" · ") { it.summary() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Add one: long-press the home screen, Widgets, Run Log. Long-press a placed widget and choose Settings to pick which one it shows. It refreshes every 30 minutes; a tap opens run-log.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val awm = AppWidgetManager.getInstance(context)
            if (awm.isRequestPinAppWidgetSupported) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { awm.requestPinAppWidget(ComponentName(context, RunLogWidgetReceiver::class.java), null, null) }) {
                    Text("Add to home screen")
                }
            }
        }

        UpdateSection()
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

    Section("Version") {
        Text("You have ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
        val r = release
        when {
            !checked -> Text("Checking for updates…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r == null -> Text("Couldn't reach GitHub releases.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.build <= Updater.currentBuild -> Text("Up to date.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                Text("${r.name} is out.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                if (r.notes.isNotBlank()) Text(r.notes.take(400), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = progress == null, onClick = {
                        if (!Updater.canInstall(context)) { Updater.openInstallPermission(context); return@Button }
                        error = null
                        progress = 0f
                        scope.launch {
                            runCatching { Updater.downloadAndInstall(context, r) { progress = it } }
                                .onFailure { error = it.message ?: "Download failed" }
                            progress = null
                        }
                    }) { Text(if (Updater.canInstall(context)) "Install update" else "Allow installs, then tap again") }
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
