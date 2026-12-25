package io.github.emmmerino.widgets

/**
 * What differs between the apps built from this repo (the product flavors in app/build.gradle.kts):
 * this is the Run Log app. The other is src/paharet/.../Brand.kt; both must have the same members.
 */
object Brand {
    const val title = "Run Log"
    const val siteName = "run-log"
    /** Address and key can be typed in by hand (run-log can live at any address). */
    const val manualSetup = true
    val light = Palette.LIGHT
    val dark = Palette.DARK

    const val connectHelp = "Easiest: open Run Log, go to Goals and tap Connect under Home screen widgets. Or fill in the address and key here."
    const val linkMissing = "The link was missing the address or the key."
    fun connected(url: String) = "Connected to $url"
    const val saveAndFetch = "Save and fetch"
    const val fetching = "Fetching…"
    fun lastFetched(time: String) = "Last fetched $time"
    const val notFetched = "Not fetched yet"
    const val widgets = "Widgets"
    const val noWidgets = "None yet: they show up here once run-log answers."
    const val addHelp = "Add one: long-press the home screen, Widgets, Run Log. Long-press a placed widget and choose Settings to pick which one it shows. It refreshes every 30 minutes, and within a minute of a sync you start with Fetch; a tap opens Run Log."
    const val addToHome = "Add to home screen"
    const val openSite = "Open Run Log"

    const val version = "Version"
    fun youHave(v: String) = "You have $v"
    const val checking = "Checking for updates…"
    const val noGithub = "Couldn't reach GitHub releases."
    const val upToDate = "Up to date."
    fun isOut(v: String) = "$v is out."
    const val installUpdate = "Install update"
    const val allowInstalls = "Allow installs, then tap again"
    const val downloadFailed = "Download failed"
    fun notifyTitle(v: String) = "Run Log $v is out"
    const val notifyText = "Tap to install the update"
    const val shortcut = "Widgets and updates"
    const val updatesChannel = "App updates"

    const val chooseTitle = "Show in this widget"
    const val chooseFetching = "Fetching from run-log…"
    const val chooseConnectFirst = "Connect to run-log in the Run Log app first. The widget will show the first one meanwhile."
    const val widgetWaiting = "Waiting for run-log…"
    const val widgetConnect = "Tap to connect to run-log"
    const val example = "Example"
    const val notConnected = "Not connected to run-log yet"
    const val wrongKey = "Wrong key (401). Check WIDGET_KEY, or tap Connect in run-log again."
}
