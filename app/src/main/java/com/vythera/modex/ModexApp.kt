package com.vythera.modex

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.vythera.modex.core.AppContainer
import com.vythera.modex.work.Notifier
import com.vythera.modex.work.UpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ModexApp : Application(), Configuration.Provider {

    lateinit var container: AppContainer
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifier.ensureChannels(this)

        // WorkManager persists periodic work across reboots on its own, but
        // re-applying on launch keeps the schedule honest if the saved
        // preference and the enqueued work ever disagree — after a restore from
        // backup, for instance.
        scope.launch {
            UpdateScheduler.apply(
                context = this@ModexApp,
                frequency = container.store.updateFrequency.first(),
                wifiOnly = container.store.wifiOnly.first(),
                requiresCharging = container.store.requiresCharging.first(),
            )
        }
    }

    /**
     * Supplied explicitly because the manifest removes WorkManager's default
     * startup initializer — without this pairing, the first
     * `WorkManager.getInstance` call throws.
     */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) Log.DEBUG else Log.INFO)
            .build()
}
