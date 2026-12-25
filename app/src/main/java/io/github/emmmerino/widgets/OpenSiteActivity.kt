package io.github.emmmerino.widgets

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle

/**
 * Opens the site from the widget in an app that is only the widget (WidgetBrand.companion): in the web app
 * Chrome installed on the home screen if there is one, else in the browser. You may change something there,
 * so the widget looks for news a few times afterwards. No screen of its own.
 */
class OpenSiteActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only this app's own site, whatever the intent says.
        val url = intent?.data?.takeIf { it.toString().startsWith(BuildConfig.SITE_URL + "/") } ?: Uri.parse(BuildConfig.SITE_URL + "/")
        val view = Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val installed = packageManager.queryIntentActivities(view, PackageManager.MATCH_ALL)
            .firstOrNull { it.activityInfo.packageName.startsWith("org.chromium.webapk") }?.activityInfo
        try {
            startActivity(if (installed == null) view else Intent(view).setComponent(ComponentName(installed.packageName, installed.name)))
        } catch (e: ActivityNotFoundException) {
            if (installed != null) runCatching { startActivity(view) }
        }
        RefreshWorker.soon(this)
        finish()
        overridePendingTransition(0, 0)
    }
}
