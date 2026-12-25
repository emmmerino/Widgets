package io.github.emmmerino.widgets

import android.app.Activity
import android.os.Bundle

/**
 * <setup scheme>://refresh (runlogwidgets://refresh), opened by the site right after you press Fetch:
 * starts SyncWatchWorker, so the widgets show the new data as soon as the sync is done instead of at
 * the next 30-minute refresh. No screen: it is see-through and closes at once, so the site stays in front.
 */
class SyncWatchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = intent?.data
        if (data?.scheme == BuildConfig.SETUP_SCHEME && data.host == "refresh") RefreshWorker.watchSync(this)
        finish()
        overridePendingTransition(0, 0)
    }
}
