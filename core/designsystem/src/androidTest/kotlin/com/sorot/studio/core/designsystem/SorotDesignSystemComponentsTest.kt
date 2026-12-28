package com.sorot.studio.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sorot.studio.core.designsystem.components.LiveStatusPill
import com.sorot.studio.core.designsystem.components.StreamHealthLevel
import com.sorot.studio.core.designsystem.components.ThumbControlButton
import com.sorot.studio.core.designsystem.theme.SorotStudioTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SorotDesignSystemComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun liveStatusPillDisplaysTikTokLiveAndDuration() {
        composeRule.setContent {
            SorotStudioTheme {
                LiveStatusPill(
                    isLive = true,
                    durationText = "04:12",
                    viewerCountText = "128 menonton",
                    healthLevel = StreamHealthLevel.HEALTHY,
                    destinationTag = "TikTok",
                )
            }
        }

        composeRule.onNodeWithText("LIVE • TikTok").assertIsDisplayed()
        composeRule.onNodeWithText("04:12").assertIsDisplayed()
        composeRule.onNodeWithText("128 menonton").assertIsDisplayed()
    }

    @Test
    fun thumbControlButtonInvokesClick() {
        var clicked = false
        composeRule.setContent {
            SorotStudioTheme {
                ThumbControlButton(
                    icon = Icons.Rounded.Mic,
                    label = "Mik",
                    onClick = { clicked = true },
                )
            }
        }

        composeRule.onNodeWithText("Mik").assertIsDisplayed()
        composeRule.onNodeWithText("Mik").performClick()
        assertTrue(clicked)
    }
}
