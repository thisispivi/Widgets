package dev.pivi.widgets.widgets

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.pivi.widgets.core.common.RefreshWidgets

/** Lets feature actions reach [WidgetRefresher] without depending on the app module. */
@Module
@InstallIn(SingletonComponent::class)
internal interface WidgetsModule {
  @Binds fun refreshWidgets(refresher: WidgetRefresher): RefreshWidgets
}
