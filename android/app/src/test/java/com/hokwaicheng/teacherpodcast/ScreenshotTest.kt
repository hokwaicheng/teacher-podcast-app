package com.hokwaicheng.teacherpodcast

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.hokwaicheng.teacherpodcast.ui.HomeScreen
import com.hokwaicheng.teacherpodcast.ui.MineScreen
import com.hokwaicheng.teacherpodcast.ui.PlayerScreen
import com.hokwaicheng.teacherpodcast.ui.ShowsScreen
import com.hokwaicheng.teacherpodcast.ui.TeacherPodcastTheme
import com.hokwaicheng.teacherpodcast.ui.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the four tabs with the app's own Compose code (Roborazzi +
 * Robolectric Native Graphics) so UI changes can be reviewed as
 * images in CI without an emulator or the teacher's phone.
 * Test-only: nothing here ships in the APK.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class ScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        composeRule.setContent {
            TeacherPodcastTheme(ThemeMode.Light) {
                Box(Modifier.fillMaxSize()) { content() }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun state() = AppState(ApplicationProvider.getApplicationContext())

    @Test fun home() = capture("tab-home") { HomeScreen(state()) }
    @Test fun shows() = capture("tab-shows") { ShowsScreen(state()) }
    @Test fun player() = capture("tab-player") { PlayerScreen(state()) }
    @Test fun mine() = capture("tab-mine") { MineScreen(state()) }
}
