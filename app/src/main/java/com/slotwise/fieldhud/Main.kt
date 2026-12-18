package com.slotwise.fieldhud

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.slotwise.fieldhud.ui.FieldHudApp
import com.slotwise.fieldhud.ui.FieldHudViewModel
import com.slotwise.fieldhud.ui.SlaStatusPanel
import com.slotwise.fieldhud.ui.SlotwiseTheme

/**
 * PICO Spatial SDK entry point. [com.slotwise.fieldhud.platform.SpatialApplication]
 * launches this function, which hosts the Slotwise Field HUD in the app's default
 * planar WindowContainer and attaches a compact SLA status Subwindow on the right.
 */
fun mainApp(scope: SpatialAppScope) = with(scope) {
    DefaultWindowContainer {
        PicoTheme {
            SlotwiseTheme {
                SlotwiseSpatialHud(
                    modifier = Modifier.windowConstraints(
                        minWidth = 960.dp,
                        minHeight = 600.dp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SlotwiseSpatialHud(modifier: Modifier = Modifier) {
    val viewModel: FieldHudViewModel = viewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = modifier.fillMaxSize()) {
        FieldHudApp(viewModel = viewModel)
        Subwindow(placement = SubwindowPlacement.Right) {
            SlaStatusPanel(
                state = state,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
