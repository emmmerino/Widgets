package io.github.emmmerino.widgets

/**
 * What differs between the apps built from this repo (the product flavors in app/build.gradle.kts):
 * this is Köksplanen, only the widget with the week's dinners. The other is
 * src/runlog/.../Brand.kt; both must have the same members.
 */
object Brand {
    const val title = "Köksplanen"
    // The web app's colours (koksplanen/index.html :root).
    val light = Palette(0xFFF2F4EF, 0xFFFFFFFF, 0xFFE8ECE5, 0xFF1C2822, 0xFF5D6C64, 0xFFD9E0D8, 0xFF2D6A4D, 0xFF2D6A4D, 0xFFE6B52E, 0xFFB23A2E)
    val dark = Palette(0xFF111714, 0xFF19211D, 0xFF151C18, 0xFFE4EBE6, 0xFF9AA9A1, 0xFF2A3530, 0xFF6DBD92, 0xFF6DBD92, 0xFFE0B43F, 0xFFE57366)

    const val openSite = "Öppna Köksplanen"

    const val version = "Version"
    fun youHave(v: String) = "Du har $v"
    const val checking = "Letar efter uppdateringar…"
    const val noGithub = "Kunde inte nå GitHub."
    const val upToDate = "Senaste versionen."
    fun isOut(v: String) = "$v finns."
    const val installUpdate = "Installera uppdateringen"
    const val allowInstalls = "Tillåt installationer och tryck igen"
    const val downloadFailed = "Nedladdningen misslyckades"
    fun notifyTitle(v: String) = "Köksplanens widget $v finns"
    const val notifyText = "Tryck för att installera uppdateringen"
    const val shortcut = "Widget och uppdateringar"
    const val updatesChannel = "Uppdateringar"

    val widget: WidgetBrand? = WidgetBrand(
        // The key comes from "Koppla widgeten" in the web app (Rätter).
        manualSetup = false,
        siteName = "Veckomenyn",
        connectHelp = "Öppna Köksplanen, gå till Rätter och tryck Koppla widgeten. Då visar widgeten er veckomeny.",
        linkMissing = "Länken saknade widget-nyckeln.",
        connected = { "Widgeten är kopplad till er veckomeny" },
        saveAndFetch = "Hämta nu",
        fetching = "Hämtar…",
        lastFetched = { time -> "Senast hämtad $time" },
        notFetched = "Inte hämtad än",
        widgets = "Widget",
        noWidgets = "Veckomenyn syns här när den har hämtats.",
        addHelp = "Håll fingret på hemskärmen, välj Widgetar och Köksplanen. Dra i kanterna för att ändra storlek. Tryck på en dag för att välja dess middag. Den uppdateras var 30:e minut och strax efter att du har öppnat Köksplanen från den.",
        addToHome = "Lägg till på hemskärmen",
        chooseTitle = "Visa i den här widgeten",
        chooseFetching = "Hämtar från Köksplanen…",
        chooseConnectFirst = "Tryck Koppla widgeten under Rätter i Köksplanen först. Under tiden visar widgeten ett exempel.",
        widgetWaiting = "Väntar på Köksplanen…",
        widgetConnect = "Tryck för att koppla",
        example = "Exempel",
        notConnected = "Widgeten är inte kopplad än",
        wrongKey = "Inloggningen gäller inte längre. Tryck Koppla widgeten i Köksplanen igen.",
        noConnection = "Ingen anslutning",
        tapPath = "/?v=plan",
        source = MenuSource::fetch,
        companion = true,
        daily = true,
    )
}
