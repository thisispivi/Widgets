package dev.pivi.widgets

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** The Hilt root; widget receivers and workers reach the graph through it. */
@HiltAndroidApp public class PiviWidgetsApplication : Application()
