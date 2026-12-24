package dev.hyperkit.demo

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import dev.hyperkit.screens.*
import dev.hyperkit.ui.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.symbol.toImageVector

class ParityTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private fun frame(name: String) {
        if (InstrumentationRegistry.getArguments().getString("inspectFrames") != "true") return
        val file = File(ui.activity.filesDir, "frame-$name.png")
        val bitmap = ui.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun pagerRetargetAndSwipe() {
        var selected by mutableStateOf("First")
        ui.setContent {
            HyperTheme(HyperAppearance(blur = false)) {
                Scaffold { _ ->
                    val items = remember { listOf("First", "Second", "Third").map {
                        HyperDestination(it, GlassNavigationItem(MiuixIcons.Symbol.Info.toImageVector(), it))
                    } }
                    HyperNavigation(items, selected, { selected = it }, Modifier.testTag("pager")) { id, _ ->
                        Box(Modifier.fillMaxSize().testTag("page-$id")) { Text("Content $id") }
                    }
                }
            }
        }
        val first = ui.onNodeWithTag("page-First", useUnmergedTree = true)
        val width = first.fetchSemanticsNode().size.width
        ui.mainClock.autoAdvance = false
        ui.onNode(hasContentDescription("Second") or hasText("Second")).performClick()
        ui.mainClock.advanceTimeBy(96)
        val x = first.fetchSemanticsNode().positionInRoot.x
        assertTrue("Expected in-flight horizontal displacement, got $x", x < 0f && x > -width)
        ui.onNode(hasContentDescription("First") or hasText("First")).performClick()
        ui.mainClock.advanceTimeBy(16)
        val x2 = first.fetchSemanticsNode().positionInRoot.x
        assertTrue("Retarget snapped to another page", kotlin.math.abs(x2 - x) < width * .4f)
        ui.mainClock.autoAdvance = true
        first.assertIsDisplayed()
        val pager = ui.onNodeWithTag("pager")
        pager.performTouchInput { swipeLeft() }
        ui.waitForIdle()
        ui.runOnIdle { assertEquals("Second", selected) }
        pager.performTouchInput { swipeRight() }
        ui.waitForIdle()
        ui.runOnIdle { assertEquals("First", selected) }
        ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.PageRight)).performSemanticsAction(SemanticsActions.PageRight)
        ui.runOnIdle { assertEquals("Second", selected) }
        ui.onNode(hasContentDescription("First") or hasText("First")).performClick()
        ui.runOnIdle { assertEquals("First", selected) }
        ui.onNode(hasContentDescription("Third") or hasText("Third")).performClick()
        ui.onNodeWithText("Content Third").assertIsDisplayed()
    }

    @Test fun editorRetainsPresentationDuringExit() {
        var visible by mutableStateOf(true)
        var submits = 0
        ui.setContent {
            HyperTheme(HyperAppearance()) {
                Scaffold { _ ->
                    HyperOverlayViewport {
                        assertNotNull(LocalHyperOverlayBackdrop.current)
                        Box(Modifier.fillMaxSize().background(Color(0xff6088ce)))
                        HyperTextInputDialog(
                            visible, "Edit", "Draft", "Cancel", if (visible) "Done" else "Different",
                            { visible = false }, { submits++; visible = false }, confirmEnabled = visible,
                        )
                    }
                }
            }
        }
        val button = ui.onNodeWithText("Done", useUnmergedTree = true)
        button.assertIsDisplayed()
        frame("editing")
        ui.mainClock.autoAdvance = false
        ui.onNodeWithText("Done").performClick()
        ui.mainClock.advanceTimeBy(64)
        button.assertExists()
        ui.onNodeWithText("Different", useUnmergedTree = true).assertDoesNotExist()
        ui.onNode(hasAnyDescendant(hasText("Done")) and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button), useUnmergedTree = true)
            .assertIsEnabled().performClick()
        assertEquals(1, submits)
        frame("dismiss")
        ui.mainClock.autoAdvance = true
        button.assertDoesNotExist()
    }

    @Test fun onlyTheFocusedDialogDismissesTheKeyboard() {
        var first by mutableStateOf(true)
        var second by mutableStateOf(false)
        var hides = 0
        val keyboard = object : SoftwareKeyboardController {
            override fun show() = Unit
            override fun hide() { hides++ }
        }
        ui.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                HyperTheme(HyperAppearance(blur = false)) {
                    Scaffold { _ ->
                        HyperTextInputDialog(first, "First", "A", "Cancel", "Save", {}, {})
                        HyperTextInputDialog(second, "Second", "B", "Cancel", "Save", {}, {})
                    }
                }
            }
        }
        ui.onNode(hasSetTextAction()).assertIsFocused()
        ui.runOnIdle { second = true }
        ui.onNode(hasSetTextAction() and hasText("B")).assertIsFocused()
        ui.runOnIdle { hides = 0; first = false }
        ui.onNode(hasSetTextAction()).assertIsFocused()
        ui.runOnIdle { assertEquals(0, hides); second = false }
        ui.runOnIdle { assertEquals(1, hides) }
    }

    @Test fun glassSamplesTheFinishedPageOnlyWhenEnabled() {
        var color by mutableStateOf(Color.Red)
        var blur by mutableStateOf(true)
        ui.setContent {
            HyperTheme(HyperAppearance(mode = HyperMode.Light, blur = blur)) {
                Scaffold { _ ->
                    HyperOverlayViewport {
                        Box(Modifier.fillMaxSize().background(color))
                        HyperDialog(true, {}, title = "Backdrop") {
                            Spacer(Modifier.fillMaxWidth().height(120.dp).testTag("sample"))
                        }
                    }
                }
            }
        }
        fun sample(): Int {
            val bitmap = ui.onNodeWithTag("sample").captureToImage().asAndroidBitmap()
            return bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        }
        val red = sample()
        ui.runOnIdle { color = Color.Blue }
        ui.mainClock.advanceTimeBy(96)
        val blue = sample()
        assertTrue(android.graphics.Color.red(red) > android.graphics.Color.red(blue) + 8)
        assertTrue(android.graphics.Color.blue(blue) > android.graphics.Color.blue(red) + 8)
        ui.runOnIdle { blur = false }
        val opaque = sample()
        ui.runOnIdle { color = Color.Red }
        ui.mainClock.advanceTimeBy(96)
        assertEquals(opaque, sample())
    }

    @Test fun galleryVisualStates() {
        var appearance by mutableStateOf(HyperAppearance())
        ui.setContent { HyperTheme(appearance) { Scaffold { _ -> Gallery(appearance) { appearance = it } } } }
        ui.onNodeWithText("Text input").assertIsDisplayed()
        frame("catalog")
        ui.onNodeWithText("Text input").performClick()
        ui.onNode(hasSetTextAction()).assertIsFocused()
        frame("glass")
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithText("Onboarding").performClick()
        ui.onNodeWithContentDescription("Continue").assertIsDisplayed()
        frame("welcome")
        ui.mainClock.autoAdvance = false
        ui.onNodeWithContentDescription("Continue").performClick()
        ui.mainClock.advanceTimeBy(128)
        frame("step")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.mainClock.advanceTimeBy(64)
        ui.mainClock.autoAdvance = true
        ui.onNodeWithContentDescription("Continue").assertIsDisplayed().performClick()
        ui.onNodeWithText("Skip").assertIsDisplayed()
        frame("permission")
        ui.onNodeWithText("Preview reminder").performClick()
        ui.onNodeWithText("Daily reminder").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Skip").performClick()
        ui.onNodeWithText("Done").assertIsDisplayed()
        frame("ready")
        ui.onNodeWithText("Done").performClick()
        ui.onNode(hasContentDescription("About") or hasText("About")).performClick()
        ui.onNodeWithText("Source code").assertIsDisplayed()
        frame("about")
        ui.onNode(hasContentDescription("Appearance") or hasText("Appearance")).performClick()
        ui.onNodeWithText("Theme mode").assertIsDisplayed()
        frame("appearance")
        ui.runOnIdle { appearance = appearance.copy(mode = HyperMode.Dark, blur = false) }
        ui.onNodeWithText("Interface scale").performScrollTo().performClick()
        ui.onNode(hasSetTextAction()).assertIsFocused()
        frame("opaque")
    }
}
