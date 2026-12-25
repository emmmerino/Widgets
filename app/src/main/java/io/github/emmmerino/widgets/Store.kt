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

    /** The site: what was typed or linked in, or (an app without manual setup) always the built-in address. */
    fun baseUrl(c: Context): String =
        (prefs(c).getString("url", "") ?: "").ifBlank { if (widgetBrand.manualSetup) "" else BuildConfig.SITE_URL }
    fun key(c: Context): String = prefs(c).getString("key", "") ?: ""
    fun isSetUp(c: Context) = baseUrl(c).isNotBlank() && key(c).isNotBlank()

    /** The widget has shown real data, but the key has stopped working. */
    fun wasSetUp(c: Context) = !isSetUp(c) && prefs(c).getLong("lastOk", 0) > 0

    fun save(c: Context, url: String, key: String) {
        prefs(c).edit().putString("url", normalizeUrl(url)).putString("key", key.trim()).apply()
    }

    /** "runlog.example.com/" -> "https://runlog.example.com" */
    fun normalizeUrl(url: String): String {
        val u = url.trim().trimEnd('/')
        return if (u.isEmpty() || u.contains("://")) u else "https://$u"
    }

    /** Where a tap on a widget goes: the site, opened in this app (see siteIntent). */
    fun appUrl(c: Context): String? = baseUrl(c).takeIf { it.isNotBlank() }?.let { it + widgetBrand.tapPath }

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
        if (!isSetUp(ctx)) return@withContext widgetBrand.notConnected.also { setStatus(ctx, it) }
        status.value = status(ctx).value.copy(loading = true)
        val source = widgetBrand.source
        val error = if (source != null) fromSource(ctx, source) else try {
            val url = "${baseUrl(ctx)}/api/widgets?key=${Uri.encode(key(ctx))}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer ${key(ctx)}")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            try {
                val code = conn.responseCode
                // Cloudflare Access in front of run-log sends the request to its login page,
                // so the answer is HTML from cloudflareaccess.com instead of run-log's JSON.
                val type = conn.contentType.orEmpty()
                if (conn.url.host.contains("cloudflareaccess.com") || (code == 200 && !type.contains("json"))) {
                    return@withContext ACCESS_BLOCKS.also { setStatus(ctx, it) }
                }
                when (code) {
                    200 -> {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val feed = try {
                            Feed.parse(body) // fails on bad JSON, before the cache is touched
                        } catch (e: Exception) {
                            return@withContext (if (body.trimStart().startsWith("<")) ACCESS_BLOCKS else "run-log sent something that isn't widgets.json")
                                .also { setStatus(ctx, it) }
                        }
                        keep(ctx, body, feed)
                        null
                    }
                    401 -> widgetBrand.wrongKey
                    404 -> "run-log has no widgets.json yet (404)"
                    503 -> "WIDGET_KEY isn't set in Cloudflare yet (503)"
                    else -> "run-log answered $code" + (errorText(conn)?.let { ": $it" } ?: "")
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            "${widgetBrand.noConnection}: ${e.message ?: e.javaClass.simpleName}"
        }
        setStatus(ctx, error)
        error
    }

    private fun fromSource(c: Context, source: (String) -> String): String? {
        val key = key(c)
        return try {
            val body = source(key)
            keep(c, body, Feed.parse(body))
            null
        } catch (e: SourceError) {
            // Not if the widget was connected again in the meantime: then there is a new key.
            if (e.signedOut && key(c) == key) prefs(c).edit().remove("key").apply()
            e.message
        } catch (e: Exception) {
            "${widgetBrand.noConnection}: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun keep(c: Context, body: String, feed: Feed) {
        val f = cacheFile(c)
        File(f.path + ".tmp").apply { writeText(body); renameTo(f) }
        (feed(c) as MutableStateFlow).value = feed
        prefs(c).edit().putLong("lastOk", System.currentTimeMillis()).apply()
    }

    private const val ACCESS_BLOCKS =
        "Cloudflare Access blocks /api/widgets: add a Bypass rule for that path (see run-log's docs/widgets.md)"

    /** run-log's {"error": "..."} on a failed request, if there is one. */
    private fun errorText(conn: HttpURLConnection): String? = runCatching {
        org.json.JSONObject(conn.errorStream.bufferedReader().use { it.readText() }).optString("error").takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun setStatus(c: Context, error: String?) {
        status.value = Status(lastOk = prefs(c).getLong("lastOk", 0), error = error, loading = false)
    }
}
