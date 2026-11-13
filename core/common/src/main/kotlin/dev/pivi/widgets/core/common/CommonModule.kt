package dev.pivi.widgets.core.common

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The dispatcher for blocking I/O: content providers, files, the network. */
@Qualifier @Retention(AnnotationRetention.BINARY) public annotation class IoDispatcher

/** A scope that outlives any screen, for work a broadcast receiver hands off with `goAsync`. */
@Qualifier @Retention(AnnotationRetention.BINARY) public annotation class ApplicationScope

/**
 * A clock that reads the system zone on every call. `Clock.systemDefaultZone()` captures the zone
 * once, so a singleton holding it would keep the old zone after the owner travels.
 */
internal object CurrentZoneClock : Clock() {
  override fun getZone(): ZoneId = ZoneId.systemDefault()

  override fun withZone(zone: ZoneId): Clock = system(zone)

  override fun instant(): Instant = Instant.now()
}

/** Bindings every module may inject: dispatchers, the application scope, and the clock. */
@Module
@InstallIn(SingletonComponent::class)
public object CommonModule {
  /** The I/O dispatcher; tests replace it with a test dispatcher. */
  @Provides @IoDispatcher public fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

  /** The process-wide scope. */
  @Provides
  @Singleton
  @ApplicationScope
  public fun applicationScope(): CoroutineScope =
    CoroutineScope(SupervisorJob() + Dispatchers.Default)

  /** The clock every time-dependent class reads, so tests can fix it. */
  @Provides public fun clock(): Clock = CurrentZoneClock
}
