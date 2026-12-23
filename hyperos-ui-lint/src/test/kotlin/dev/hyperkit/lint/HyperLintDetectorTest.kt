package dev.hyperkit.lint

import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import com.android.tools.lint.checks.infrastructure.TestFiles.manifest
import com.android.tools.lint.checks.infrastructure.TestFiles.xml
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import org.junit.Test

class HyperLintDetectorTest {

    private val composableStub = kotlin(
        """
        package androidx.compose.runtime
        annotation class Composable
        """,
    ).indented()

    private val miuixStubs = kotlin(
        """
        package top.yukonga.miuix.kmp.glass
        import androidx.compose.runtime.Composable
        @Composable fun GlassDialog(show: Boolean) {}
        @Composable fun GlassBottomSheet(show: Boolean) {}
        @Composable fun GlassTopAppBar(title: String) {}
        """,
    ).indented()

    private val buttonStub = kotlin(
        """
        package top.yukonga.miuix.kmp.basic
        object ButtonDefaults {
            fun buttonColorsPrimary(disabledColor: Int = 0): Int = disabledColor
        }
        """,
    ).indented()

    @Test
    fun flagsRawGlassOverlayCallsInAppCode() {
        lint()
            .files(
                composableStub,
                miuixStubs,
                kotlin(
                    """
                    package org.example.sample
                    import androidx.compose.runtime.Composable
                    import top.yukonga.miuix.kmp.glass.GlassDialog
                    import top.yukonga.miuix.kmp.glass.GlassBottomSheet
                    import top.yukonga.miuix.kmp.glass.GlassTopAppBar

                    @Composable
                    fun SampleScreen() {
                        GlassTopAppBar(title = "Home")
                        GlassDialog(show = true)
                        GlassBottomSheet(show = true)
                    }
                    """,
                ).indented(),
            )
            .issues(HyperUiDetector.RAW_OVERLAY_USAGE)
            .allowMissingSdk()
            .run()
            .expectErrorCount(3)
    }

    @Test
    fun allowsRawGlassOverlayInsideHyperOsLibraryPackage() {
        lint()
            .files(
                composableStub,
                miuixStubs,
                kotlin(
                    """
                    package dev.hyperkit.ui
                    import androidx.compose.runtime.Composable
                    import top.yukonga.miuix.kmp.glass.GlassDialog

                    @Composable
                    fun HyperDialogWrapper() {
                        GlassDialog(show = true)
                    }
                    """,
                ).indented(),
            )
            .issues(HyperUiDetector.RAW_OVERLAY_USAGE)
            .allowMissingSdk()
            .run()
            .expectClean()
    }

    @Test
    fun flagsDisabledColorOverrideOnSubmitButton() {
        lint()
            .files(
                buttonStub,
                kotlin(
                    """
                    package org.example.sample
                    import top.yukonga.miuix.kmp.basic.ButtonDefaults

                    fun badButton(): Int = ButtonDefaults.buttonColorsPrimary(disabledColor = 0xFF0000)
                    fun goodButton(): Int = ButtonDefaults.buttonColorsPrimary()
                    """,
                ).indented(),
            )
            .issues(HyperUiDetector.DISABLED_COLOR_OVERRIDE)
            .allowMissingSdk()
            .run()
            .expectErrorCount(1)
    }

    @Test
    fun flagsSharedPreferencesInCompositionButAllowsLaunchedEffect() {
        lint()
            .files(
                composableStub,
                kotlin(
                    """
                    package org.example.sample
                    import androidx.compose.runtime.Composable

                    class FakeContext {
                        fun getSharedPreferences(name: String, mode: Int): Any = name
                    }
                    @Composable fun LaunchedEffect(key: Any?, block: () -> Unit) {}

                    @Composable
                    fun BadScreen(ctx: FakeContext) {
                        val prefs = ctx.getSharedPreferences("app", 0)
                        LaunchedEffect(Unit) {
                            ctx.getSharedPreferences("app", 0)
                        }
                    }
                    """,
                ).indented(),
            )
            .issues(HyperUiDetector.PREFS_IN_COMPOSITION)
            .allowMissingSdk()
            .run()
            .expectErrorCount(1)
    }

    @Test
    fun flagsMissingAdjustResizeInManifest() {
        lint()
            .files(
                manifest(
                    """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="org.example.sample">
                        <application>
                            <activity android:name=".MainActivity" />
                            <activity android:name=".OkActivity" android:windowSoftInputMode="adjustResize" />
                        </application>
                    </manifest>
                    """,
                ).indented(),
            )
            .issues(HyperManifestAndCopyDetector.MISSING_ADJUST_RESIZE)
            .allowMissingSdk()
            .run()
            .expectErrorCount(1)
    }

    @Test
    fun flagsMiddleDotInStringResources() {
        lint()
            .files(
                xml(
                    "res/values/strings.xml",
                    """
                    <resources>
                        <string name="bad">Tower 6 · 17/F</string>
                        <string name="good">Tower 6, 17/F</string>
                    </resources>
                    """,
                ).indented(),
            )
            .issues(HyperManifestAndCopyDetector.MIDDLE_DOT_COPY)
            .allowMissingSdk()
            .run()
            .expectErrorCount(1)
    }
}
