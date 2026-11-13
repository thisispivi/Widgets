package dev.pivi.widgets

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import dev.pivi.widgets.core.common.ApplicationScope
import dev.pivi.widgets.refresh.RefreshScheduler
import dev.pivi.widgets.widgets.WidgetRefresher
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The Hilt root. On every start it schedules the background jobs (idempotently), redraws the
 * widgets and publishes their previews; it also hands WorkManager the Hilt worker factory, so
 * workers get their repositories injected.
 */
@HiltAndroidApp
public class PiviWidgetsApplication : Application(), Configuration.Provider {
  @Inject internal lateinit var workerFactory: HiltWorkerFactory
  @Inject internal lateinit var refresher: WidgetRefresher
  @Inject internal lateinit var scheduler: RefreshScheduler
  @Inject @ApplicationScope internal lateinit var scope: CoroutineScope

  override val workManagerConfiguration: Configuration
    get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

  override fun onCreate() {
    super.onCreate()
    scope.launch {
      scheduler.scheduleAll()
      refresher.refresh()
      refresher.publishPreviews()
    }
  }
}
