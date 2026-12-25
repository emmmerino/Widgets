package io.github.emmmerino.widgets

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/**
 * The app's icon opens the site in full screen (a Trusted Web Activity: androidbrowserhelper's
 * LauncherActivity in AndroidManifest.xml, which runs the site in Chrome without an address bar once
 * the site's /.well-known/assetlinks.json names this app). This screen, MainActivity, holds the widget
 * connection and updates: a long-press on the icon shows it as a shortcut.
 */
const val LAUNCHER = "com.google.androidbrowserhelper.trusted.LauncherActivity"

/** Opens [url] (a page of the site) in the app, full screen, or (WidgetBrand.companion) in the site's own app. */
fun siteIntent(c: Context, url: String? = null): Intent =
    if (Brand.widget?.companion == true) Intent(Intent.ACTION_VIEW, Uri.parse(url ?: "${BuildConfig.SITE_URL}/")).setClass(c, OpenSiteActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    else Intent(Intent.ACTION_VIEW, url?.let { Uri.parse(it) }).setClassName(c, LAUNCHER)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** The long-press shortcut on the app icon to the widget and update screen. */
fun addSettingsShortcut(c: Context) {
    val info = ShortcutInfoCompat.Builder(c, "settings")
        .setShortLabel(Brand.shortcut)
        .setIcon(IconCompat.createWithResource(c, R.mipmap.ic_launcher))
        .setIntent(Intent(Intent.ACTION_MAIN).setClass(c, MainActivity::class.java))
        .build()
    runCatching { ShortcutManagerCompat.pushDynamicShortcut(c, info) }
}
