package dev.hyperkit.screens

import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.lerp
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.hyperkit.motion.LocalHyperBlurEnabled
import dev.hyperkit.motion.WithoutTextMotion
import dev.hyperkit.screens.vendor.nexioui.material.*
import dev.hyperkit.screens.vendor.nexioui.textbutton.TextButton
import dev.hyperkit.screens.vendor.nexioui.theme.*
import dev.hyperkit.screens.vendor.softglass.*
import dev.hyperkit.screens.vendor.softglass.backdrop.GlassBackdrop
import dev.hyperkit.screens.vendor.softglass.backdrop.backdrops.rememberCanvasBackdrop
import dev.hyperkit.ui.LocalHyperBackdrop
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class HyperAction(
    val label: String,
    val enabled: Boolean = true,
    val busy: Boolean = false,
    val onClick: () -> Unit,
)

private class PageSample(val page: LayerBackdrop) : GlassBackdrop {
    override val isCoordinatesDependent = true
    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) = with(page) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor = 1f) }
}

/** Overlay on the bottom edge of a captured page. Reserve its measured height in the scroll content. */
@Composable
fun HyperWorkflowActions(
    primary: HyperAction,
    modifier: Modifier = Modifier,
    secondary: HyperAction? = null,
    page: LayerBackdrop? = LocalHyperBackdrop.current,
) = WorkflowActions(primary, modifier, secondary, page, finish = false)

@Composable
internal fun WorkflowActions(
    primary: HyperAction,
    modifier: Modifier,
    secondary: HyperAction?,
    page: LayerBackdrop?,
    finish: Boolean,
) {
    val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val blur = LocalHyperBlurEnabled.current && page != null
    val material = remember(blur) { NexioMaterial(if (blur) NexioMaterialLevel.Soft else NexioMaterialLevel.None) }
    val backdrop = if (page != null && blur) {
        DisposableEffect(page) {
            page.registerConsumer()
            onDispose { page.unregisterConsumer() }
        }
        remember(page) { PageSample(page) }
    } else rememberCanvasBackdrop { }
    SoftGlassTheme(
        isDark = dark, hasWallpaper = false,
        level = if (blur) GlassMaterialLevel.SOFT else GlassMaterialLevel.NONE,
    ) {
        CompositionLocalProvider(
            LocalNexioDark provides dark,
            LocalNexioColorScheme provides if (dark) NexioDarkColorScheme else NexioLightColorScheme,
        ) {
            BoxWithConstraints(modifier.fillMaxWidth().imePadding().navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)), contentAlignment = Alignment.BottomCenter) {
                val bottom = lerp(16.dp, 38.dp, ((maxHeight - 680.dp) / 60.dp).coerceIn(0f, 1f))
                Column(Modifier.widthIn(max = 656.dp).fillMaxWidth().padding(horizontal = 28.dp)
                    .padding(top = 16.dp, bottom = bottom), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOfNotNull(primary, secondary).forEachIndexed { index, action ->
                        val enabled = action.enabled && !action.busy
                        val white = finish && index == 0
                        val ink = if (white || (index != 0 && !dark)) Color.Black else Color.White
                        val loading by animateFloatAsState(if (action.busy) 1f else 0f, tween(150), label = "Submission")
                        var label by remember { mutableStateOf(action.label) }
                        if (!action.busy) label = action.label
                        WithoutTextMotion {
                            Box(contentAlignment = Alignment.Center) {
                                TextButton(
                                    text = label,
                                    fillColor = if (white) Color.White else null,
                                    textColor = ink.copy(alpha = 1f - loading),
                                    onClick = { if (enabled) action.onClick() },
                                    enabled = enabled, primary = index == 0,
                                    material = material, backdrop = backdrop, minHeight = 50.dp,
                                    primaryTintStrength = if (enabled || action.busy) 1f else 0.45f,
                                    actionModifier = if (action.busy) Modifier.clearAndSetSemantics {
                                        contentDescription = action.label
                                        disabled()
                                        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                                    } else Modifier,
                                )
                                if (loading > 0f) InfiniteProgressIndicator(
                                    modifier = Modifier.graphicsLayer { alpha = loading }, color = ink, size = 20.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
