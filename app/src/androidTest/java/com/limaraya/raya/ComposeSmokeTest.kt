package com.limaraya.raya

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
    fun materialTextRenders() {
        composeRule.setContent {
            MaterialTheme {
                Text("Raya")
            }
        }
        composeRule.onNodeWithText("Raya").assertIsDisplayed()
    }
}
