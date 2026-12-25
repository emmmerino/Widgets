package io.github.emmmerino.widgets

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(Updater.CHANNEL, Brand.updatesChannel, NotificationManager.IMPORTANCE_DEFAULT)
        )
        RefreshWorker.schedule(this)
        if (Brand.widget?.daily == true) NewDayWorker.schedule(this)
        if (Brand.widget?.companion != true) addSettingsShortcut(this)
    }
}
