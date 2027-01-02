# Run Log and Köksplanen for Android

Two Android apps from one codebase (product flavors in `app/build.gradle.kts`):

| flavor | app | opens | package |
|---|---|---|---|
| `runlog` | Run Log | [run-log](https://github.com/emmmerino/run-log) | `io.github.emmmerino.widgets` (the first app's id, so it updates in place) |
| `koksplanen` | Köksplanen widget | [Köksplanen](https://emmmerino.github.io/koksplanen/) ([koksplanen](https://github.com/emmmerino/koksplanen)), only the widget | `app.koksplanen.widget` |

Run Log's icon opens the site in full screen as a Trusted Web Activity (Chrome without an address
bar: the site's `/.well-known/assetlinks.json` names the package and the signing key). So the site
itself updates as before, sign-in and notifications are the site's own, and only the widgets are native.
Köksplanen is only a widget: see below.

På håret was an app here too (flavor `paharet`, package `app.paharet`) until December 2026. It only opened
[paharet.app](https://paharet.app), which the web app does as well. Its last version is 1.28, in release v28; installed
copies keep working as long as paharet.app serves its `assetlinks.json`, but get no more updates.

Run Log's widget fetches `widgets.json` from the site's `/api/widgets` every 30 minutes, and right after a sync you
start or something you save in the site (run-log opens `runlogwidgets://refresh`: the app then checks every 15 seconds
for a few minutes until the new data is there), and is drawn from it, in the site's colours (light or dark with
the phone; with `"look": "glass"` in the art, run-log's Night glass look: navy glass in both modes, Sora and Inter), as a running track: the last seven days on the infield, a tile per day, and a lane for each of the week's goals. **What it says, and a new widget made of plain blocks, is a change in the site only** (run-log: `sync/widgets.py` and `docs/widgets.md`). A tap on the widget opens the app; when the newest run still has no effort logged, the art carries `"ask": "/?log=<date>"`, the line under the track asks in the first lane's colour, and a tap opens "How was it?" in the app straight away (effort and legs, a tap each).

The widget code is shared (`app/src/main/`). An app has a widget when its `Brand.widget` is filled in and it has
`res/xml/run_log_widget.xml`; one without sets `Brand.widget = null` and takes the widget out in its own manifest.

```
app/src/main/java/.../Feed.kt          reads widgets.json (stat, compare, bars and text blocks; unknown ones are skipped)
app/src/main/java/.../RunLogWidget.kt  the widget (Jetpack Glance): the picture if the widget has "art", else its blocks
app/src/main/java/.../Art.kt           reads "art": week (Run Log), menu (Köksplanen)
app/src/main/java/.../ArtPainter.kt    draws it for the widget's size, once for light and once for dark
app/src/main/java/.../MenuPainter.kt   Köksplanen's week; PlatePainter.kt draws the plates
app/src/main/java/.../Site.kt          the site in full screen, and the icon's long-press shortcut to MainActivity
app/src/main/java/.../Store.kt         site address and key, the last widgets.json (kept, so it works offline)
app/src/main/java/.../Refresh.kt       fetch every 30 minutes (WorkManager), and the watch right after a sync
app/src/main/java/.../SyncWatchActivity.kt  <scheme>://refresh from the site: starts that watch (no screen)
app/src/main/java/.../ConfigureActivity.kt  when you place a widget: which one it shows
app/src/main/java/.../MainActivity.kt  widget connection and updates (long-press the app icon)
app/src/main/java/.../WidgetBrand.kt   the widget's texts, filled in by an app that has one
app/src/main/java/.../Updater.kt       self-update from this repo's GitHub releases
app/src/<flavor>/                      Brand.kt (texts, colours), names, icon, example data
.github/workflows/build.yml            builds the signed APKs; on main also publishes the ones that changed as a release
.github/workflows/previews.yml         pull requests: draws Run Log's and Köksplanen's widgets in an emulator ("widget-previews")
signing/release.p12                    the signing key (both apps), locked with the KEYSTORE_PASSWORD secret
```

Connecting the widget: run-log's **Connect** (the gear) opens `runlogwidgets://setup?url=...&key=...`.

## Köksplanen's widget

Tonight's dinner as a plate seen from above, and the six days after it. The site is an installed web app of its own, so
this app is only the widget (`WidgetBrand.companion`): its icon opens the settings, and a tap on a day opens the web
app where that day's dinner is chosen (`?v=plan&day=2026-12-29`).

- **Data.** Köksplanen has no server, so `MenuSource.kt` reads the household's `days` and `dishes` straight from
  Firestore and makes the `widgets.json` itself (`"art": {"kind": "menu"}`). Every 30 minutes, 1, 4 and 12 minutes
  after you opened Köksplanen from the widget, and a redraw just after midnight.
- **Connecting.** **Koppla widgeten** in Köksplanen (Rätter, on Android) opens `koksplanen-widget://setup?key=<household>.<refresh token>`
  with this app as the only receiver. The refresh token is the same sign-in the web app has, kept in the app's private storage and
  left out of backups. The widget only reads.
- **Plates.** `Plates.kt` picks a plate from the dish's name and ingredients ("split:salmon+potatoes+dill"), and
  `PlatePainter.kt` draws it. A dish nothing fits gets a plate with a knife and fork: add a word to `Plates.kt`.

The APKs: `releases/latest/download/run-log.apk` and `.../koksplanen.apk` are always the newest, and the
app store (emanuel.dad) links there.

## Install (once per phone)

1. On the phone, open the newest release under **Releases** in this repo (or the app store) and download
   `run-log.apk` or `koksplanen.apk`.
2. Open it. Android asks to allow installs from your browser ("unknown sources"): allow, install.
3. Open the app. Run Log: tap the gear and then **Connect the home screen widgets** (or long-press the
   app icon > Widgets and updates, and type in the address and key).
   Köksplanen: open the web app, go to **Rätter** and tap **Koppla widgeten**.
4. Run Log's widget: long-press the home screen > **Widgets** > **Run Log**, or tap **Add to home screen** in the app.

New phone: same steps. Nothing else moves.

## Updates

Every change merged to `main` builds a new version (GitHub Actions) and publishes it as a release, with
only the apps whose code changed: `app/src/runlog/` is Run Log,
`app/src/koksplanen/` is Köksplanen, and the shared code (`app/src/main/`, Gradle files) is both. An app that didn't change offers no update; its
`<app>.apk` link keeps pointing at its last version. A change to docs or workflows only makes no release.
The apps check once a day and show a notification; tap it and then **Install update**. The
first time, Android asks to allow installs from the app.

## Setup in GitHub (once)

The build signs the app with `signing/release.p12`. Its password goes in a repo secret:
Settings > Secrets and variables > Actions > New repository secret, name `KEYSTORE_PASSWORD`.
Every version must be signed with this same key, or Android won't install it over the last one.
Don't lose the password: without it a new version means uninstalling the app and placing the widgets again.

## Fonts

Archivo, Barlow Condensed, Figtree, Quicksand and Bricolage Grotesque (the same as on the sites), all under the SIL Open Font License.

## Building yourself

Android Studio, open the folder, Run. Without `KEYSTORE_PASSWORD` set, builds use the debug key.
