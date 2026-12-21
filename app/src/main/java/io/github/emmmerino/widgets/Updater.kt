package io.github.emmmerino.widgets

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Self-update from this repo's GitHub releases. GitHub Actions tags each build v<build number>
 * and attaches the signed APK; the app compares that number with its own versionCode.
 */
object Updater {
    const val CHANNEL = "updates"
    private const val NOTIFICATION_ID = 1

    data class Release(val build: Int, val name: String, val apkUrl: String, val notes: String)

    val currentBuild get() = BuildConfig.VERSION_CODE

    /** The newest release, or null when there is none or GitHub can't be reached. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(BuildConfig.RELEASES_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                if (conn.responseCode != 200) return@runCatching null
                val o = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val build = o.optString("tag_name").removePrefix("v").toIntOrNull() ?: return@runCatching null
                val assets = o.optJSONArray("assets") ?: return@runCatching null
                val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                    // One release holds every app's APK (run-log-1.N.apk, paharet-1.N.apk): pick this app's.
                    .firstOrNull { it.optString("name").let { n -> n.startsWith(BuildConfig.APK_NAME + "-") && n.endsWith(".apk") } } ?: return@runCatching null
                Release(build, o.optString("name").ifBlank { "1.$build" }, apk.getString("browser_download_url"), o.optString("body"))
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /** Once a day from the refresh worker: a notification when a newer version is out. */
    suspend fun checkInBackground(c: Context) {
        val prefs = c.getSharedPreferences("updates", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("lastCheck", 0) < 20 * 60 * 60 * 1000L) return
        val r = latest() ?: return
        prefs.edit().putLong("lastCheck", now).apply()
        if (r.build <= currentBuild || prefs.getInt("notified", 0) == r.build) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(Brand.notifyTitle(r.name))
            .setContentText(Brand.notifyText)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(c).notify(NOTIFICATION_ID, n) }
        prefs.edit().putInt("notified", r.build).apply()
    }

    /** Android asks once to allow installs from this app ("unknown sources"). */
    fun canInstall(c: Context) = c.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(c: Context) {
        c.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Downloads the APK and hands it to Android's installer, which asks you to confirm. */
    suspend fun downloadAndInstall(c: Context, r: Release, progress: (Float) -> Unit) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(c.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val out = File(dir, "${BuildConfig.APK_NAME}-${r.build}.apk")
            var url = URL(r.apkUrl)
            var conn: HttpURLConnection
            var hops = 0
            while (true) { // GitHub sends release downloads on via a redirect
                conn = (url.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    setRequestProperty("Accept", "application/octet-stream")
                }
                val code = conn.responseCode
                if (code in 300..399 && hops++ < 5) {
                    url = URL(url, conn.getHeaderField("Location")); conn.disconnect(); continue
                }
                if (code != 200) { conn.disconnect(); error("Download failed ($code)") }
                break
            }
            try {
                val total = conn.contentLengthLong
                conn.inputStream.use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            output.write(buf, 0, n); done += n
                            if (total > 0) progress(done.toFloat() / total)
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            out
        }
        val uri = FileProvider.getUriForFile(c, "${c.packageName}.files", file)
        c.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
