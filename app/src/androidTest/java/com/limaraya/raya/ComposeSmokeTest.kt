package com.limaraya.raya

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.limaraya.raya.ui.components.rayaGlass
import com.limaraya.raya.ui.components.RayaPickerSheet
import com.limaraya.raya.ui.components.LocalRayaGlassUnoccluded
import com.limaraya.raya.ui.components.LocalRouteActive
import com.limaraya.raya.ui.components.rayaGlassCaptureAvailable
import com.limaraya.raya.ui.theme.RayaTheme
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

/**
 * Pure composable smoke test: proves the Compose test host renders on a
 * device without launching the gallery or its permission flow.
 */
class ComposeSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun glassDoesNotSampleAcrossDialogWindow() {
        composeRule.setContent {
            RayaTheme {
                var show by remember { mutableStateOf(false) }
                Button(onClick = { show = true }, modifier = Modifier.rayaGlass(CircleShape)) {
                    Text(if (rayaGlassCaptureAvailable()) "Host capture" else "Host fallback")
                }
                if (show) Dialog(onDismissRequest = { show = false }) {
                    // Real separate Android window, with inherited theme locals.
                    Box(Modifier.size(120.dp).rayaGlass(CircleShape)) {
                        Text(if (rayaGlassCaptureAvailable()) "Wrong capture" else "Dialog fallback")
                    }
                }
            }
        }
        val hostLabel = if (Build.VERSION.SDK_INT >= 33) "Host capture" else "Host fallback"
        composeRule.onNodeWithText(hostLabel).assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Dialog fallback").assertIsDisplayed()
    }

    @Test
    fun occludedAndInactiveControlsDoNotRegisterAtRootOverlay() {
        composeRule.setContent {
            RayaTheme {
                androidx.compose.foundation.layout.Column {
                    CompositionLocalProvider(LocalRayaGlassUnoccluded provides false) {
                        Box(Modifier.size(80.dp).rayaGlass(CircleShape)) {
                            Text(if (rayaGlassCaptureAvailable()) "Occluded capture" else "Occluded fallback")
                        }
                    }
                    CompositionLocalProvider(LocalRouteActive provides false) {
                        Box(Modifier.size(80.dp).rayaGlass(CircleShape)) {
                            Text(if (rayaGlassCaptureAvailable()) "Inactive capture" else "Inactive fallback")
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithText("Occluded fallback").assertIsDisplayed()
        composeRule.onNodeWithText("Inactive fallback").assertIsDisplayed()
    }

    @Test
    fun pickerIndexTransitionsKeepTheSameWindow() {
        var ready by mutableStateOf(false)
        var currentView: android.view.View? = null
        composeRule.setContent {
            RayaTheme {
                RayaPickerSheet(onDismiss = {}) {
                    val view = LocalView.current
                    SideEffect { currentView = view }
                    Text(if (ready) "Indexed media" else "Indexing media")
                }
            }
        }
        composeRule.onNodeWithText("Indexing media").assertIsDisplayed()
        val loadingView = composeRule.runOnIdle {
            assertNotNull(currentView)
            currentView
        }
        composeRule.runOnIdle { ready = true }
        composeRule.onNodeWithText("Indexed media").assertIsDisplayed()
        composeRule.runOnIdle { assertSame(loadingView, currentView) }
        composeRule.runOnIdle { ready = false }
        composeRule.onNodeWithText("Indexing media").assertIsDisplayed()
        composeRule.runOnIdle { assertSame(loadingView, currentView) }
    }

    @Test
    fun materialTextRenders() {
        composeRule.setContent {
            MaterialTheme {
                Text("Raya")
            }
        }
        composeRule.onNodeWithText("Raya").assertIsDisplayed()
    }
}
