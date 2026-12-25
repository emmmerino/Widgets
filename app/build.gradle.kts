plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub Actions sets these: every build gets a higher version, so the app can tell when a newer one is out.
val buildNumber = (System.getenv("BUILD_NUMBER") ?: "1").toInt()
// The signing key is signing/release.p12, locked with the KEYSTORE_PASSWORD repo secret.
val keystorePassword = System.getenv("KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }

android {
    namespace = "io.github.emmmerino.widgets"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.emmmerino.widgets"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.$buildNumber"
        // Where the app looks for new versions (GitHub releases of this repo).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "RELEASES_API", "\"https://api.github.com/repos/emmmerino/Widgets/releases/latest\"")
    }

    // One app per site: each opens its site in full screen (a Trusted Web Activity), and Run Log
    // also has the site's home screen widgets. What differs is set here and in src/<flavor>/ (Brand.kt, names, icon, colours).
    // Köksplanen is only the widget. All are signed with the same key and published in the same release (.github/workflows/build.yml).
    flavorDimensions += "site"
    productFlavors {
        create("runlog") {
            dimension = "site"
            // The first app's id, so it updates in place over Run Log Widgets and the placed widgets stay.
            applicationId = "io.github.emmmerino.widgets"
            site("https://run-log.emmmetswe.workers.dev", setupScheme = "runlogwidgets", apkName = "run-log")
        }
        create("paharet") {
            dimension = "site"
            applicationId = "app.paharet"
            site("https://paharet.app", apkName = "paharet")
        }
        // Only the widget: the site is a web app that is installed on its own (WidgetBrand.companion).
        create("koksplanen") {
            dimension = "site"
            applicationId = "app.koksplanen.widget"
            site("https://emmmerino.github.io/koksplanen", setupScheme = "koksplanen-widget", apkName = "koksplanen")
        }
    }

    signingConfigs {
        create("release") {
            if (keystorePassword != null) {
                storeFile = rootProject.file("signing/release.p12")
                storeType = "pkcs12"
                storePassword = keystorePassword
                keyAlias = "runlog"
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Without the password (a pull request, or a build on your own computer) the debug key is used.
            signingConfig = if (keystorePassword != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // The Trusted Web Activity launcher (opens the site in Chrome without an address bar).
    implementation("com.google.androidbrowserhelper:androidbrowserhelper:2.5.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.datastore:datastore-preferences:1.1.3")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")

    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}

/** The site this app opens (and gets its widgets from), the APK's name in releases, and in an app with widgets the link scheme of the site's Connect button. */
fun com.android.build.api.dsl.ApplicationProductFlavor.site(url: String, apkName: String, setupScheme: String = "") {
    buildConfigField("String", "SITE_URL", "\"$url\"")
    buildConfigField("String", "SETUP_SCHEME", "\"$setupScheme\"")
    buildConfigField("String", "APK_NAME", "\"$apkName\"")
    manifestPlaceholders["siteUrl"] = url
    manifestPlaceholders["siteHost"] = url.removePrefix("https://")
    manifestPlaceholders["setupScheme"] = setupScheme
}
