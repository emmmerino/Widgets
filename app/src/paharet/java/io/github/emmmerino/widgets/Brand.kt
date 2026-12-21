package io.github.emmmerino.widgets

/**
 * What differs between the apps built from this repo (the product flavors in app/build.gradle.kts):
 * this is the På håret app. The other is src/runlog/.../Brand.kt; both must have the same members.
 */
object Brand {
    const val title = "På håret"
    const val siteName = "På håret"
    /** Always paharet.app: the key comes from the button "Lägg till widget" in the game (Profil). */
    const val manualSetup = false
    // På håret's colours (public/style.css), for this app's own screens. The widget gets them from /api/widgets.
    val light = Palette(0xFFBFE3E0, 0xFFFFFFFF, 0xFFEEF3F2, 0xFF3F3D56, 0xFF6F6C86, 0xFFDCDAE6, 0xFFD9875A, 0xFF4FA585, 0xFFD9AB3D, 0xFFCC6D6D)
    val dark = Palette(0xFF1B1A28, 0xFF2C2A40, 0xFF24233A, 0xFFECEBF5, 0xFFAEABC6, 0xFF3A3852, 0xFFF2A477, 0xFF6CC4A1, 0xFFF4C95D, 0xFFE98A8A)

    const val connectHelp = "Öppna På håret, gå till Profil och tryck Lägg till widget. Då kopplas widgeten till ditt konto."
    const val linkMissing = "Länken saknade widget-nyckeln."
    fun connected(url: String) = "Widgeten är kopplad till ditt konto"
    const val saveAndFetch = "Hämta nu"
    const val fetching = "Hämtar…"
    fun lastFetched(time: String) = "Senast hämtad $time"
    const val notFetched = "Inte hämtad än"
    const val widgets = "Widgetar"
    const val noWidgets = "Inga än: de syns här när På håret har svarat."
    const val addHelp = "Håll fingret på hemskärmen, välj Widgetar och På håret. Håll på en widget och välj Inställningar för att byta vad den visar. Den uppdateras var 30:e minut, och ett tryck öppnar spelet."
    const val addToHome = "Lägg till på hemskärmen"
    const val openSite = "Öppna På håret"

    const val version = "Version"
    fun youHave(v: String) = "Du har $v"
    const val checking = "Letar efter uppdateringar…"
    const val noGithub = "Kunde inte nå GitHub."
    const val upToDate = "Senaste versionen."
    fun isOut(v: String) = "$v finns."
    const val installUpdate = "Installera uppdateringen"
    const val allowInstalls = "Tillåt installationer och tryck igen"
    const val downloadFailed = "Nedladdningen misslyckades"
    fun notifyTitle(v: String) = "På håret $v finns"
    const val notifyText = "Tryck för att installera uppdateringen"
    const val shortcut = "Widget och uppdateringar"
    const val updatesChannel = "Uppdateringar"

    const val chooseTitle = "Visa i den här widgeten"
    const val chooseFetching = "Hämtar från På håret…"
    const val chooseConnectFirst = "Tryck Lägg till widget under Profil i På håret först. Under tiden visar widgeten ett exempel."
    const val widgetWaiting = "Väntar på På håret…"
    const val widgetConnect = "Tryck för att koppla widgeten"
    const val example = "Exempel"
    const val notConnected = "Widgeten är inte kopplad än"
    const val wrongKey = "Fel widget-nyckel. Tryck Lägg till widget i På håret igen."
}
