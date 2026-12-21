# Run Log Widgets

Android home screen widgets for [run-log](https://github.com/emmmerino/run-log). Run Log itself stays
a PWA (Android doesn't let a PWA have home screen widgets); this small app only draws widgets.

It fetches `widgets.json` from run-log's `/api/widgets` every 30 minutes and draws each widget from
it, in run-log's colours (light or dark with the phone) and its Barlow Condensed numbers. **A new
widget or a changed layout is a change in run-log only** (`sync/widgets.py`, see run-log's
`docs/widgets.md`): this app doesn't need an update for that. A tap on a widget opens run-log.

```
app/src/main/java/.../Feed.kt          reads widgets.json (stat, compare, bars and text blocks; unknown ones are skipped)
app/src/main/java/.../RunLogWidget.kt  the widget (Jetpack Glance): lays out the blocks for its size
app/src/main/java/.../Store.kt         run-log address and key, the last widgets.json (kept, so it works offline)
app/src/main/java/.../Refresh.kt       fetch every 30 minutes (WorkManager)
app/src/main/java/.../ConfigureActivity.kt  when you place a widget: which one it shows
app/src/main/java/.../MainActivity.kt  the app: connection, the widgets run-log offers, updates
app/src/main/java/.../Updater.kt       self-update from this repo's GitHub releases
app/src/main/assets/sample-widgets.json  example data shown until it is connected
.github/workflows/build.yml            builds the signed APK; on main also publishes it as a release
.github/workflows/previews.yml         pull requests: draws the widget in an emulator (artifact "widget-previews")
signing/release.p12                    the signing key, locked with the KEYSTORE_PASSWORD secret
```

## Install (once per phone)

1. On the phone, open the newest release under **Releases** in this repo and download
   `run-log-widgets-1.N.apk`.
2. Open it. Android asks to allow installs from your browser ("unknown sources"): allow, install.
3. Open **Run Log** (the PWA), go to **Goals** and tap **Connect** under Home screen widgets. The widget
   app opens with the address and key filled in. (Or type them in the widget app yourself.)
4. Long-press the home screen > **Widgets** > **Run Log**, or tap **Add to home screen** in the app.

New phone: same steps. Nothing else moves.

## Updates

Every change merged to `main` builds a new version (GitHub Actions) and publishes it as a release.
The app checks once a day and shows a notification; open the app and tap **Install update**. The
first time, Android asks to allow installs from Run Log Widgets.

## Setup in GitHub (once)

The build signs the app with `signing/release.p12`. Its password goes in a repo secret:
Settings > Secrets and variables > Actions > New repository secret, name `KEYSTORE_PASSWORD`.
Every version must be signed with this same key, or Android won't install it over the last one.
Don't lose the password: without it a new version means uninstalling the app and placing the widgets again.

## Building yourself

Android Studio, open the folder, Run. Without `KEYSTORE_PASSWORD` set, builds use the debug key.
