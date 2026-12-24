package dev.hyperkit.demo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import dev.hyperkit.screens.*
import dev.hyperkit.test.*
import dev.hyperkit.ui.*
import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme

class GalleryTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun rapidReopenAndImeConfirmation() {
        var show by mutableStateOf(true)
        var saved = emptyList<String>()
        ui.setContent {
            HyperTheme(HyperAppearance()) {
                Scaffold { _ ->
                    HyperTextInputDialog(
                        show, "Scale", "100", "Cancel", "Save", { show = false },
                        { saved = saved + it; show = false },
                        maxLength = 3, inputFilter = { it.filter(Char::isDigit) },
                        validate = { if ((it.toIntOrNull() ?: 0) in 80..110) null else "Out of range" },
                    )
                }
            }
        }
        val field = ui.onNode(hasSetTextAction())
        field.assertIsFocused().performTextReplacement("7")
        ui.onNodeWithText("Out of range").assertExists()
        field.performImeAction()
        ui.runOnIdle { assertTrue(saved.isEmpty()) }
        ui.mainClock.autoAdvance = false
        ui.runOnUiThread { show = false }
        ui.mainClock.advanceTimeBy(48)
        ui.runOnUiThread { show = true }
        ui.mainClock.advanceTimeBy(48)
        ui.mainClock.autoAdvance = true
        field.assertIsFocused().assertTextContains("100")
        field.performTextReplacement("9a5")
        ui.onNodeWithText("Out of range").assertDoesNotExist()
        field.performImeAction()
        ui.runOnIdle { assertEquals(listOf("95"), saved) }
        field.assertDoesNotExist()
    }

    @Test fun validationRejectsStaleResults() {
        var saved by mutableStateOf("")
        ui.setContent {
            HyperTheme(HyperAppearance()) {
                Scaffold { _ ->
                    HyperTextInputDialog(
                        true, "Name", "", "Cancel", "Save", {}, { saved = it },
                        validateAsync = { text ->
                            kotlinx.coroutines.delay(250)
                            if (text == "taken") "Already taken" else null
                        },
                    )
                }
            }
        }
        val field = ui.onNode(hasSetTextAction())
        field.performTextReplacement("taken")
        ui.mainClock.advanceTimeBy(500)
        ui.onNodeWithText("Already taken").assertExists()
        field.performTextReplacement("available")
        ui.mainClock.advanceTimeBy(500)
        ui.onNodeWithText("Already taken").assertDoesNotExist()
        ui.onNodeWithText("Save").performClick()
        ui.runOnIdle { assertEquals("available", saved) }
    }

    @Test fun setupActionsAndBack() {
        var page by mutableIntStateOf(0)
        ui.setContent {
            HyperTheme(HyperAppearance(blur = false)) {
                HyperOnboarding(
                    HyperSetupStep("stage-$page", "Step $page", "Preview",
                        HyperAction("Next") { page++ }, HyperAction("Skip") { page = 2 }),
                    onBack = { page-- },
                )
            }
        }
        ui.onNodeWithText("Next").assertNoOverlapWith(ui.onNodeWithText("Skip"), 8.dp)
        ui.onNodeWithText("Next").performClick()
        ui.onNodeWithText("Step 1").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Step 0").assertIsDisplayed()
    }

    @Test fun catalogSearchAndSheet() {
        ui.setContent { HyperTheme(HyperAppearance()) { Scaffold { _ -> Gallery(HyperAppearance()) {} } } }
        val search = ui.onNodeWithTag("hyper_topbar_search")
        val info = ui.onNodeWithTag("hyper_topbar_info")
        assertHorizontalRowSpaced(listOf(search, info))
        search.performClick()
        ui.onNode(hasSetTextAction()).performTextInput("feedback")
        ui.onNodeWithText("Feedback").performClick()
        ui.onNodeWithText("No entries").assertIsDisplayed()
        info.performClick()
        ui.onNodeWithText("Explore the controls", substring = true).assertIsDisplayed()
    }

    @Test fun appearanceAndAbout() {
        var value by mutableStateOf(HyperAppearance(blur = false))
        var about by mutableStateOf(false)
        ui.setContent {
            HyperTheme(value) {
                Scaffold { _ ->
                    if (about) HyperAboutScreen("Demo", "Version 1", { Mark() },
                        List(15) { n -> HyperAction("Link $n") {} })
                    else HyperAppearanceScreen(value, { value = it })
                }
            }
        }
        ui.onNodeWithText("Monet colors").performClick()
        ui.onNodeWithText("Accent color").assertIsDisplayed()
        ui.onNodeWithText("Interface scale").performScrollTo().performClick()
        ui.waitUntil(5_000) { ui.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasSetTextAction()).performTextReplacement("110")
        ui.onNodeWithText("Apply").performClick()
        ui.runOnIdle { assertEquals(110, value.scale); about = true }
        ui.onNodeWithText("Version 1").assertIsDisplayed()
        ui.onNodeWithText("Link 14").performScrollTo().assertIsDisplayed()
    }

    @Test fun tabsRetainStateAcrossRailChange() {
        var wide by mutableStateOf(false)
        ui.setContent {
            val base = LocalDensity.current
            val density = if (wide) Density(1f) else base
            CompositionLocalProvider(LocalDensity provides density) {
                HyperTheme(HyperAppearance(blur = false)) { Scaffold { _ -> Gallery(HyperAppearance()) {} } }
            }
        }
        ui.onNodeWithText("Animated rows").performClick()
        ui.onNodeWithText("Amber").assertIsDisplayed()
        ui.onNode(hasContentDescription("Appearance") or hasText("Appearance")).performClick()
        ui.onNodeWithText("Theme mode").assertIsDisplayed()
        ui.runOnIdle { wide = true }
        ui.onNode(hasContentDescription("Catalog") or hasText("Catalog")).performClick()
        ui.onNodeWithText("Amber").assertIsDisplayed()
    }

    @Test fun lightControls() = controls(HyperMode.Light, 1f)
    @Test fun largeDarkControls() = controls(HyperMode.Dark, 1.4f)

    private fun controls(mode: HyperMode, font: Float) {
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, font)) {
                HyperTheme(HyperAppearance(mode, blur = false)) {
                    Column(Modifier.requiredWidth(310.dp).background(MiuixTheme.colorScheme.surface)
                        .testTag("controls").padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HyperDialogActions("Cancel", "Apply changes", {}, {})
                        HyperSubmitButton("Continue", {}, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        ui.onNodeWithText("Cancel").assertNoOverlapWith(ui.onNodeWithText("Apply changes"), 8.dp)
        ui.onNodeWithText("Apply changes", useUnmergedTree = true).assertSingleLineLabel()
        ui.onNodeWithText("Continue").assertIsDisplayed()
        // Typography and rasterization are pinned to the reference emulator.
        assumeTrue(Build.VERSION.SDK_INT == 35)
        val pixels = ui.onNodeWithTag("controls").captureToImage().asAndroidBitmap()
        checkGolden("controls-${mode.name}.png", pixels)
    }

    private fun checkGolden(name: String, actual: Bitmap) {
        val test = InstrumentationRegistry.getInstrumentation()
        val file = File(test.targetContext.filesDir, name)
        file.outputStream().use { actual.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (InstrumentationRegistry.getArguments().getString("recordGoldens") == "true") return
        val expected = test.context.assets.open(name).use { BitmapFactory.decodeStream(it) }
        assertEquals(expected.width, actual.width)
        assertEquals(expected.height, actual.height)
        var changed = 0
        for (y in 0 until actual.height) for (x in 0 until actual.width) {
            val a = expected.getPixel(x, y)
            val b = actual.getPixel(x, y)
            if ((0..24 step 8).any { abs(((a shr it) and 255) - ((b shr it) and 255)) > 12 }) changed++
        }
        assertTrue("$name changed by $changed pixels", changed <= actual.width * actual.height * 0.005)
    }
}
