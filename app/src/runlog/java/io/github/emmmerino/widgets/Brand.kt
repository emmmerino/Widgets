package io.github.emmmerino.widgets

/**
 * What differs between the apps built from this repo (the product flavors in app/build.gradle.kts):
 * this is the Run Log app. Every flavor has its own Brand.kt with the same members.
 */
object Brand {
    const val title = "Run Log"
    val light = Palette.LIGHT
    val dark = Palette.DARK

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

    val widget: WidgetBrand? = WidgetBrand(
        // Address and key can be typed in by hand (run-log can live at any address).
        manualSetup = true,
        siteName = "run-log",
        connectHelp = "Easiest: open Run Log, tap the gear and then Connect the home screen widgets. Or fill in the address and key here.",
        linkMissing = "The link was missing the address or the key.",
        connected = { url -> "Connected to $url" },
        saveAndFetch = "Save and fetch",
        fetching = "Fetching…",
        lastFetched = { time -> "Last fetched $time" },
        notFetched = "Not fetched yet",
        widgets = "Widgets",
        noWidgets = "None yet: they show up here once run-log answers.",
        addHelp = "Add one: long-press the home screen, Widgets, Run Log. Long-press a placed widget and choose Settings to pick which one it shows. It refreshes every 30 minutes, and a minute or two after a sync you start or something you save in the app; a tap opens Run Log.",
        addToHome = "Add to home screen",
        chooseTitle = "Show in this widget",
        chooseFetching = "Fetching from run-log…",
        chooseConnectFirst = "Connect to run-log in the Run Log app first. The widget will show the first one meanwhile.",
        widgetWaiting = "Waiting for run-log…",
        widgetConnect = "Tap to connect to run-log",
        example = "Example",
        notConnected = "Not connected to run-log yet",
        wrongKey = "Wrong key (401). Check WIDGET_KEY, or tap Connect in run-log again.",
    )
}
