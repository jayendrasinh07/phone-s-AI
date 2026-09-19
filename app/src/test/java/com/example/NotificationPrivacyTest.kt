package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.data.db.NotificationEntity
import com.example.overlay.NotificationOverlayCard
import com.example.ui.theme.MyApplicationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationPrivacyTest {
    @get:Rule val compose = createComposeRule()

    private fun showNotification(isPrivate: Boolean) {
        compose.setContent {
            MyApplicationTheme {
                NotificationOverlayCard(
                    notification = NotificationEntity(1, "test.app", "Title", "Secret message", 1, isPrivate, false, "Sender"),
                    neonAccent = Color.Blue,
                    textPrimary = Color.White,
                    textSecondary = Color.Gray,
                    glassCardBg = Color.Black,
                    glassCardBorder = Color.Gray
                )
            }
        }
    }

    @Test fun privateMessageStaysHiddenWithoutFaceVerification() {
        showNotification(true)
        compose.onNodeWithText("Secret message").assertIsNotDisplayed()
        compose.onNodeWithText("Sender").assertIsNotDisplayed()
        compose.onNodeWithText("Unlock your phone to view this notification.").assertIsDisplayed()
    }

    @Test fun publicMessageRemainsReadable() {
        showNotification(false)
        compose.onNodeWithText("Secret message").assertIsDisplayed()
        compose.onNodeWithText("Sender").assertIsDisplayed()
    }
}
