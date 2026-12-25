package io.github.emmmerino.widgets

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * Fetches widgets.json every 30 minutes (when there is a network) and redraws every widget. Right after a sync: SyncWatchWorker.
 * Also looks for a new version of the app, which is all it does in an app without a widget.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val error = if (Brand.widget != null) Store.refresh(applicationContext).also { RunLogWidget().updateAll(applicationContext) } else null
        Updater.checkInBackground(applicationContext)
        // A network error is retried by WorkManager; a wrong key or missing setup waits for the next run.
        return if (error != null && error.startsWith("No connection") && runAttemptCount < 3) Result.retry() else Result.success()
    }

    companion object {
        private const val PERIODIC = "refresh-30min"
        private const val NOW = "refresh-now"
        private const val WATCH = "watch-sync"
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(c: Context) {
            // Without a widget there is only the update check, which looks at most once a day.
            val minutes = if (Brand.widget != null) 30L else 12 * 60L
            val req = PeriodicWorkRequestBuilder<RefreshWorker>(minutes, TimeUnit.MINUTES).setConstraints(online).build()
            // UPDATE: an app that already runs every 30 minutes gets the new interval, and its next run stays put.
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        fun now(c: Context) {
            val req = OneTimeWorkRequestBuilder<RefreshWorker>().setConstraints(online).build()
            WorkManager.getInstance(c).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, req)
        }

        /** The site just started a Garmin sync (its Fetch buttons): watch for the new widgets.json. */
        fun watchSync(c: Context) {
            val req = OneTimeWorkRequestBuilder<SyncWatchWorker>().setConstraints(online).build()
            WorkManager.getInstance(c).enqueueUniqueWork(WATCH, ExistingWorkPolicy.REPLACE, req)
        }
    }
}

/**
 * Runs once after a Fetch press in the site (SyncWatchActivity): the sync takes about 1-3 minutes, so this
 * waits a bit, then fetches widgets.json every 15 seconds until its "updated" moves on, redraws the
 * widgets and stops. It gives up after 8 minutes (a slow or failed sync), and the 30-minute refresh
 * carries on as before. A few small requests, only right after you asked for new data.
 */
class SyncWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        if (!Store.isSetUp(c)) return Result.success()
        val before = Store.feed(c).value?.updated
        val end = System.currentTimeMillis() + GIVE_UP_MS
        delay(FIRST_LOOK_MS)
        while (true) {
            val error = Store.refresh(c)
            val now = Store.feed(c).value?.updated
            if (error == null && now != null && now != before) {
                RunLogWidget().updateAll(c)
                return Result.success()
            }
            if (System.currentTimeMillis() + EVERY_MS > end) break
            delay(EVERY_MS)
        }
        RunLogWidget().updateAll(c) // shows "updated" as it is, and any error
        return Result.success()
    }

    private companion object {
        const val FIRST_LOOK_MS = 45_000L
        const val EVERY_MS = 15_000L
        const val GIVE_UP_MS = 8 * 60_000L // a worker may run for at most 10 minutes
    }
}
