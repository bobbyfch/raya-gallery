package com.limaraya.raya.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.limaraya.raya.ui.components.RayaAlertDialog
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.theme.RayaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * First executed-interaction tests (JVM + Robolectric, no emulator):
 * until now every test was logic-only, so button wiring, dialog
 * confirm/dismiss, and rapid repeated taps were never run by a test.
 * Device/emulator journeys remain separate, honest Not Tested rows in
 * docs/INTERACTION-COVERAGE.md.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xxhdpi")
class InteractionSmokeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun primaryButtonFiresAndSurvivesRapidClicks() {
        var clicks = 0
        compose.setContent {
            RayaTheme {
                RayaPrimaryButton(label = "Buka Info", onClick = { clicks++ })
            }
        }
        val button = compose.onNodeWithText("Buka Info")
        button.assertIsDisplayed()
        repeat(20) { button.performClick() }
        assertEquals(20, clicks)
    }

    @Test fun dialogConfirmAndDismissAreWired() {
        var confirmed = 0
        var dismissed = 0
        compose.setContent {
            RayaTheme {
                var open by remember { mutableStateOf(true) }
                if (open) {
                    RayaAlertDialog(
                        onDismissRequest = { dismissed++; open = false },
                        title = { Text("Buang perubahan?") },
                        confirmButton = {
                            TextButton(onClick = { confirmed++; open = false }) {
                                Text("Buang")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { dismissed++; open = false }) {
                                Text("Lanjut edit")
                            }
                        },
                    )
                }
            }
        }
        compose.onNodeWithText("Buang perubahan?").assertIsDisplayed()
        compose.onNodeWithText("Lanjut edit").performClick()
        assertEquals(0, confirmed)
        assertEquals(1, dismissed)
    }

    @Test fun dialogConfirmClosesExactlyOnce() {
        var confirmed = 0
        compose.setContent {
            RayaTheme {
                var open by remember { mutableStateOf(true) }
                var label by remember { mutableIntStateOf(0) }
                if (open) {
                    RayaAlertDialog(
                        onDismissRequest = { open = false },
                        title = { Text("Hapus $label") },
                        confirmButton = {
                            TextButton(onClick = { confirmed++; label++; open = false }) {
                                Text("Hapus")
                            }
                        },
                    )
                } else {
                    Text("Tertutup")
                }
            }
        }
        compose.onNodeWithText("Hapus").performClick()
        compose.onNodeWithText("Tertutup").assertIsDisplayed()
        assertTrue(confirmed == 1)
    }
}
