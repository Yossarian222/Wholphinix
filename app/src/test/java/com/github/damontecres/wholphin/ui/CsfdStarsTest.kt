package com.github.damontecres.wholphin.ui

import android.app.Application
import android.content.pm.ActivityInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import com.github.damontecres.wholphin.test.TestActivity
import com.github.damontecres.wholphin.ui.components.CsfdPromptStars
import com.github.damontecres.wholphin.ui.components.halfSteps
import com.github.damontecres.wholphin.ui.components.starFill
import com.github.damontecres.wholphin.ui.theme.WholphinTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.UUID

@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
// Unlike NATIVE it is not in the touch mode, where nothing can be focused
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(application = HiltTestApplication::class, sdk = [34])
@RunWith(RobolectricTestRunner::class)
class CsfdStarsTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val addActivityToRobolectricRule =
        object : TestWatcher() {
            override fun starting(description: Description?) {
                val appContext: Application = ApplicationProvider.getApplicationContext()
                val activityInfo =
                    ActivityInfo().apply {
                        name = TestActivity::class.java.name
                        packageName = appContext.packageName
                    }
                shadowOf(appContext.packageManager).addOrUpdateActivity(activityInfo)
            }
        }

    @get:Rule(order = 2)
    val composeTestRule = createAndroidComposeRule<TestActivity>()

    private var itemId by mutableStateOf(UUID.randomUUID())
    private var chosen by mutableStateOf<Float?>(null)

    private fun show() {
        composeTestRule.setContent {
            WholphinTheme {
                CsfdPromptStars(itemId = itemId, chosen = chosen, onClick = { chosen = it })
            }
        }
    }

    private fun press(
        half: Int,
        key: Key,
    ) = composeTestRule.onNodeWithTag("csfd_stars_$half").assertIsFocused().performKeyInput { pressKey(key) }

    @Test
    fun `Left and right move by half a star`() {
        show()
        // Not rated yet: starts on 3 stars
        press(6, Key.DirectionRight)
        press(7, Key.DirectionCenter)
        composeTestRule.runOnIdle { assertEquals(3.5f, chosen) }
        // The focus stays on the chosen half
        press(7, Key.DirectionLeft)
        press(6, Key.DirectionLeft)
        press(5, Key.DirectionCenter)
        composeTestRule.runOnIdle { assertEquals(2.5f, chosen) }
    }

    @Test
    fun `All ten ratings can be chosen`() {
        chosen = .5f
        show()
        for (half in 1..10) {
            press(half, Key.DirectionCenter)
            composeTestRule.runOnIdle { assertEquals(half / 2f, chosen) }
            press(half, Key.DirectionRight)
        }
        // Does not wrap around
        composeTestRule.onNodeWithTag("csfd_stars_10").assertIsFocused()
    }

    @Test
    fun `The prompt starts on 3 stars even when the first half was focused already`() {
        show()
        composeTestRule.onNodeWithTag("csfd_stars_1").requestFocus().assertIsFocused()
        composeTestRule.runOnIdle { itemId = UUID.randomUUID() }
        composeTestRule.onNodeWithTag("csfd_stars_6").assertIsFocused()
    }

    @Test
    fun `Star fill`() {
        assertEquals(listOf(1f, 1f, 1f, .5f, 0f), (1..5).map { starFill(3.5f, it) })
        assertEquals(listOf(.5f, 0f, 0f, 0f, 0f), (1..5).map { starFill(.5f, it) })
        assertEquals(List(5) { 0f }, (1..5).map { starFill(null, it) })
        assertEquals(listOf(0, 1, 7, 10), listOf(0f, .5f, 3.5f, 5f).map { halfSteps(it) })
    }
}
