package com.limaraya.raya.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSearchPill
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaSegmented
import com.limaraya.raya.ui.theme.RayaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Gerbang visual permukaan kunci (Roborazzi, JVM tanpa emulator).
 * Tes perilaku tidak melihat teks kepotong/overlap; golden image
 * menangkapnya. Baseline direkam di runner CI yang sama lewat
 * workflow record-screenshots, verify jalan di CI biasa.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xxhdpi")
class ScreenshotGateTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun controlsLight() {
        compose.setContent {
            RayaTheme {
                Column(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(16.dp),
                ) {
                    RayaSegmented(
                        options = listOf("all" to "All", "albums" to "Albums",
                            "collections" to "Collections", "smart" to "Smart", "ai" to "AI"),
                        selected = "collections",
                        onSelect = {},
                    )
                    RayaSearchPill(value = "", onValueChange = {}, placeholder = "Search photos")
                    RayaPrimaryButton(label = "Save", onClick = {})
                    RayaSecondaryButton(label = "Cancel", onClick = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}
