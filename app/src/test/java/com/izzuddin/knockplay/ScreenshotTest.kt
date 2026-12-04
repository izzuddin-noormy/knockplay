package com.izzuddin.knockplay

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.izzuddin.knockplay.ui.KnockTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the real screens to PNG files (build/screens) so the UI can be reviewed without a phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w384dp-h854dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String) {
        rule.mainClock.advanceTimeBy(2500)
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun start(pos: Position, running: Boolean = true) {
        rule.mainClock.autoAdvance = false
        LiveBus.running.value = running
        LiveBus.position.value = pos
        rule.setContent { KnockTheme { App() } }
    }

    @Test fun homePocket() { start(Position.POCKET); shot("1_home_pocket") }
    @Test fun homeTable() { start(Position.TABLE); shot("2_home_table") }
    @Test fun homeWalkingOff() { start(Position.WALKING, running = false); shot("3_home_off") }
    @Test fun detail() {
        start(Position.SITTING)
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Sitting").performClick()
        shot("4_detail_sitting")
    }
    @Test fun homeWalking() { start(Position.WALKING); shot("5_home_walking") }
}
