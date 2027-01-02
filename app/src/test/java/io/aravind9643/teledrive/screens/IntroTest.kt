package io.aravind9643.teledrive.screens

import android.content.Context
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.onRoot
import io.aravind9643.core.ui.intro.IntroStore
import io.aravind9643.core.ui.theme.CoreTheme
import io.aravind9643.core.ui.theme.ThemeMode
import io.aravind9643.core.ui.theme.ThemeSettings
import io.aravind9643.teledrive.feature.intro.IntroScreen
import io.aravind9643.teledrive.feature.intro.Tour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IntroTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun fresh() = IntroStore(context).reset()

    @Test fun `the tour shows on the first launch and not after it is finished`() {
        val first = Tour(IntroStore(context))
        assertTrue(first.showing.value)
        first.finish()
        assertFalse(first.showing.value)
        // The next launch remembers.
        assertFalse(Tour(IntroStore(context)).showing.value)
        // Settings can bring it back.
        Tour(IntroStore(context)).apply { replay(); assertTrue(showing.value) }
    }

    @Test fun `skipping finishes the tour`() {
        var finished = 0
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { IntroScreen { finished++ } } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/intro.png")
        compose.onNodeWithText("Skip").performClick()
        assertEquals(1, finished)
    }

    @Test fun `the folder demo fills as shapes are tapped`() {
        compose.setContent { CoreTheme(ThemeSettings(mode = ThemeMode.LIGHT)) { IntroScreen {} } }
        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("0 files").assertExists()
        compose.onNode(androidx.compose.ui.test.SemanticsMatcher("adds photos") { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.OnClick)?.label == "Add photos" }).performClick()
        compose.onNodeWithText("1 file").assertExists()
        compose.onNodeWithText("Beach 1.jpg").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/intro_demo.png")
    }
}
