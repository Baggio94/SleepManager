package com.med.sleepmanager

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.med.sleepmanager.ui.controller.ControllerState
import com.med.sleepmanager.ui.controller.LocalController
import com.med.sleepmanager.ui.screens.RecommendedOption
import com.med.sleepmanager.ui.screens.SetupScreen
import com.med.sleepmanager.ui.theme.SleepManagerTheme
import java.io.File
import java.io.FileInputStream
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** On first launch, both buttons show without scrolling on every console. */
@RunWith(AndroidJUnit4::class)
class SetupLayoutTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val wireless =
        RecommendedOption(R.string.home_wireless, R.string.setup_wireless_helper_description)
    private val batterySaver =
        RecommendedOption(R.string.battery_saver, R.string.setup_battery_saver_description)
    private val pauseSound =
        RecommendedOption(R.string.pause_game, R.string.setup_pause_description)
    private val statusBar =
        RecommendedOption(R.string.restore_full_screen, R.string.setup_status_bar_description)

    @After
    fun resetDisplay() {
        shell("wm size reset")
        shell("wm density reset")
    }

    @Test
    fun square360dp() = verify("square360", 720, 720, 320, "RG Rotate", wireless)

    @Test
    fun square411dp() = verify("square411", 720, 720, 280, "RG Rotate", wireless)

    @Test
    fun square480dp() = verify("square480", 720, 720, 240, "RG Rotate", wireless)

    @Test
    fun nearlySquareWithThreeOptions() =
        verify("nearlySquare", 1240, 1080, 320, "Pocket Classic", wireless, batterySaver, pauseSound)

    @Test
    fun wide3by2() = verify("wide3by2", 960, 640, 240, "KONKR Pocket Advance", wireless, batterySaver)

    @Test
    fun wide16by9WithEveryOption() =
        verify("wide16by9", 1920, 1080, 369, "Odin 3", wireless, batterySaver, pauseSound, statusBar)

    /** The button hints take room at the bottom once a button is pressed. */
    @Test
    fun square411dpWithButtonHints() =
        verify("square411hints", 720, 720, 280, "RG Rotate", wireless, controllerInUse = true)

    @Test
    fun nearlySquareWithButtonHints() =
        verify(
            "nearlySquareHints", 1240, 1080, 320, "Pocket Classic", wireless, batterySaver, pauseSound,
            controllerInUse = true
        )

    private fun verify(
        name: String,
        widthPx: Int,
        heightPx: Int,
        densityDpi: Int,
        device: String,
        vararg options: RecommendedOption,
        controllerInUse: Boolean = false
    ) {
        applyDisplay(widthPx, heightPx, densityDpi)
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                CompositionLocalProvider(LocalController provides ControllerState().apply { active = controllerInUse }) {
                    SleepManagerTheme(
                        useSystemColors = false,
                        largerText = device == "Pocket Classic"
                    ) {
                        SetupScreen(options.toList(), onUseRecommended = {}, onChooseMyself = {}, device = device)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        save(name)
        val screen = composeRule.onNodeWithTag("setup_screen").fetchSemanticsNode().boundsInRoot
        val button = composeRule.onNodeWithTag("choose_myself").fetchSemanticsNode()
        val bottom = button.positionInRoot.y + button.size.height
        assertTrue("$name: Choose myself ends at $bottom, the screen at ${screen.bottom}", bottom <= screen.bottom)
    }

    private fun applyDisplay(widthPx: Int, heightPx: Int, densityDpi: Int) {
        shell("wm size ${widthPx}x$heightPx")
        shell("wm density $densityDpi")
        composeRule.activityRule.scenario.awaitDisplay(densityDpi)
    }

    private fun shell(command: String): String {
        val descriptor =
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return FileInputStream(descriptor.fileDescriptor)
            .bufferedReader()
            .use { it.readText() }
            .also { descriptor.close() }
    }

    private fun save(name: String) {
        val directory =
            File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "setup-screenshots")
                .apply { mkdirs() }
        val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
