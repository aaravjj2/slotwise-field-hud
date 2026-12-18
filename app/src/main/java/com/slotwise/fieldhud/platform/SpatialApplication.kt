package com.slotwise.fieldhud.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.slotwise.fieldhud.mainApp

/**
 * Starts the Slotwise Field HUD spatial composition declared in [mainApp].
 */
class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
