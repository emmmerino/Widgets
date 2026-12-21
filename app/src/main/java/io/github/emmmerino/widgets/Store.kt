package io.github.emmmerino.widgets

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Settings (run-log address and WIDGET_KEY) and the last widgets.json, kept so widgets work offline. */
object Store {
    private const val PREFS = "settings"
    private var feedFlow: MutableStateFlow<Feed?>? = null
    private val status = MutableStateFlow(Status())

    data class Status(val lastOk: Long = 0, val error: String? = null, val loading: Boolean = false)

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun cacheFile(c: Context) = File(c.filesDir, "widgets.json")

    fun baseUrl(c: Context): String = prefs(c).getString("url", "") ?: ""
    fun key(c: Context): String = prefs(c).getString("key", "") ?: ""
    fun isSetUp(c: Context) = baseUrl(c).isNotBlank() && key(c).isNotBlank()

    fun save(c: Context, url: String, key: String) {
        prefs(c).edit().putString("url", normalizeUrl(url)).putString("key", key.trim()).apply()
    }

    /** "runlog.example.com/" -> "https://runlog.example.com" */
    fun normalizeUrl(url: String): String {
        val u = url.trim().trimEnd('/')
        return if (u.isEmpty() || u.contains("://")) u else "https://$u"
    }

    /** Where a tap on a widget goes: the run-log PWA (Android hands its address to the installed app). */
    fun appUrl(c: Context): String? = baseUrl(c).takeIf { it.isNotBlank() }?.let { "$it/" }

    @Synchronized
    fun feed(c: Context): StateFlow<Feed?> {
        feedFlow?.let { return it }
        val f = cacheFile(c.applicationContext)
        val cached = if (f.exists()) runCatching { Feed.parse(f.readText()) }.getOrNull() else null
        return MutableStateFlow(cached ?: sample(c)).also { feedFlow = it }
    }

    /** Example data in the run-log format, shown until the first real fetch. */
    private fun sample(c: Context): Feed? =
        runCatching { Feed.parse(c.assets.open("sample-widgets.json").bufferedReader().use { it.readText() }) }.getOrNull()

    fun status(c: Context): StateFlow<Status> {
        if (status.value.lastOk == 0L) status.value = status.value.copy(lastOk = prefs(c).getLong("lastOk", 0))
        return status
    }

    /** Fetches widgets.json and saves it. Returns null when it worked, else a short reason. */
    suspend fun refresh(c: Context): String? = withContext(Dispatchers.IO) {
        val ctx = c.applicationContext
        if (!isSetUp(ctx)) return@withContext "Not connected to run-log yet".also { setStatus(ctx, it) }
        status.value = status(ctx).value.copy(loading = true)
        val error = try {
            val url = "${baseUrl(ctx)}/api/widgets?key=${Uri.encode(key(ctx))}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer ${key(ctx)}")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            try {
                when (val code = conn.responseCode) {
                    200 -> {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val feed = Feed.parse(body) // throws on bad JSON, before the cache is touched
                        val f = cacheFile(ctx)
                        File(f.path + ".tmp").apply { writeText(body); renameTo(f) }
                        (feed(ctx) as MutableStateFlow).value = feed
                        prefs(ctx).edit().putLong("lastOk", System.currentTimeMillis()).apply()
                        null
                    }
                    401 -> "Wrong key (401). Check WIDGET_KEY."
                    404 -> "run-log has no widgets.json yet (404)"
                    503 -> "WIDGET_KEY isn't set in Cloudflare yet (503)"
                    else -> "run-log answered $code"
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            "No connection: ${e.message ?: e.javaClass.simpleName}"
        }
        setStatus(ctx, error)
        error
    }

    private fun setStatus(c: Context, error: String?) {
        status.value = Status(lastOk = prefs(c).getLong("lastOk", 0), error = error, loading = false)
    }
}
