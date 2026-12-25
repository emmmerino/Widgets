package io.github.emmmerino.widgets

/**
 * What differs between the apps built from this repo (the product flavors in app/build.gradle.kts):
 * this is the På håret app. The other is src/runlog/.../Brand.kt; both must have the same members.
 */
object Brand {
    const val title = "På håret"
    // På håret's colours (public/style.css), for this app's own screens.
    val light = Palette(0xFFBFE3E0, 0xFFFFFFFF, 0xFFEEF3F2, 0xFF3F3D56, 0xFF6F6C86, 0xFFDCDAE6, 0xFFD9875A, 0xFF4FA585, 0xFFD9AB3D, 0xFFCC6D6D)
    val dark = Palette(0xFF1B1A28, 0xFF2C2A40, 0xFF24233A, 0xFFECEBF5, 0xFFAEABC6, 0xFF3A3852, 0xFFF2A477, 0xFF6CC4A1, 0xFFF4C95D, 0xFFE98A8A)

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
    const val shortcut = "Uppdateringar"
    const val updatesChannel = "Uppdateringar"

    /** No home screen widget, only the site in full screen. src/paharet/AndroidManifest.xml takes out its parts. */
    val widget: WidgetBrand? = null
}
