package dev.hyperkit.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hyperkit.motion.LocalHyperBlurEnabled
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class HyperDestination(val id: String, val item: GlassNavigationItem)

/** Stable IDs preserve each tab's saveable state through reordering and window changes.
 * Use [bottomClearance] in the scrolling content's bottom padding.
 */
@Composable
fun HyperNavigation(
    destinations: List<HyperDestination>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    railBreakpoint: Dp = 600.dp,
    content: @Composable (id: String, bottomClearance: Dp) -> Unit,
) {
    val index = destinations.indexOfFirst { it.id == selected }
    require(index >= 0 && destinations.distinctBy { it.id }.size == destinations.size)
    val state = rememberSaveableStateHolder()
    val items = destinations.map { it.item }
    val select: (Int) -> Unit = { target ->
        destinations.getOrNull(target)?.id?.takeIf { it != selected }?.let(onSelect)
    }
    val page = if (LocalHyperBlurEnabled.current) rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface) else null
    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val wide = maxWidth >= railBreakpoint
        val density = LocalDensity.current
        var barHeight by remember(density, wide) { mutableStateOf(GlassNavigationBarDefaults.Height + 32.dp) }
        val rail = GlassNavigationRailDefaults.ExpandedWidth + GlassNavigationRailDefaults.Margin * 2
        // This capture belongs exclusively to the sibling navigation surface.
        // A descendant sampling its own parent would create a RenderNode cycle.
        AnimatedContent(
            targetState = selected,
            modifier = Modifier.fillMaxSize().then(if (page == null) Modifier else Modifier.layerBackdrop(page))
                .padding(start = if (wide) rail else 0.dp),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "HyperKit tab",
        ) { id ->
            val active = id == selected
            val guard = if (active) Modifier else Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
            if (destinations.any { it.id == id }) Box(guard.fillMaxSize()) {
                state.SaveableStateProvider(id) { content(id, if (wide) 0.dp else barHeight) }
            }
        }
        if (wide) {
            GlassNavigationRail(items, index, select, page, showToggle = false)
        } else {
            GlassNavigationBar(
                items, index, select, page,
                modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 520.dp)
                    .onSizeChanged { barHeight = with(density) { it.height.toDp() } }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
}
