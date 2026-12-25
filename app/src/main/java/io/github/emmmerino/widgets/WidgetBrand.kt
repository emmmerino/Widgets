package io.github.emmmerino.widgets

/** What the widget and its settings say in an app that has one (Brand.widget); null there means no widget. */
class WidgetBrand(
    /** True when the address and key can be typed in by hand, false when the site is always BuildConfig.SITE_URL. */
    val manualSetup: Boolean,
    val siteName: String,
    val connectHelp: String,
    val linkMissing: String,
    val connected: (String) -> String,
    val saveAndFetch: String,
    val fetching: String,
    val lastFetched: (String) -> String,
    val notFetched: String,
    val widgets: String,
    val noWidgets: String,
    val addHelp: String,
    val addToHome: String,
    val chooseTitle: String,
    val chooseFetching: String,
    val chooseConnectFirst: String,
    val widgetWaiting: String,
    val widgetConnect: String,
    val example: String,
    val notConnected: String,
    val wrongKey: String,
    val noConnection: String = "No connection",
    /** The page of the site a tap on the widget opens. */
    val tapPath: String = "/",
    /** For a site without /api/widgets: gets the key and makes the widgets.json itself, or throws [SourceError]. */
    val source: ((String) -> String)? = null,
    /** True when the app is only the widget: its icon opens MainActivity, and the site opens as its own installed app (OpenSiteActivity). */
    val companion: Boolean = false,
    /** True when the widget shows today's date in some way: it is redrawn just after midnight. */
    val daily: Boolean = false,
)

/** Why [WidgetBrand.source] couldn't make a widgets.json. [signedOut]: the key is no longer any good and is forgotten. */
class SourceError(message: String, val signedOut: Boolean = false) : Exception(message)

/** For the code that only runs in an app with a widget. */
val widgetBrand: WidgetBrand get() = checkNotNull(Brand.widget) { "This app has no widget" }
