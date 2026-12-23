package dev.hyperkit.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

/** Page-owned backdrop sampled by glass bars, dialogs, and sheets. */
val LocalHyperBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * OS4 Glass top bar that guarantees 8 dp spacing between paired trailing actions so
 * adjacent [GlassIconButton] controls can never touch or overlap.
 */
@Composable
fun HyperTopBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    isContentScrolled: Boolean,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    backdrop: LayerBackdrop? = LocalHyperBackdrop.current,
    back: (() -> Unit)? = null,
    backContentDescription: String = "Back",
    compactTitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    titleAlpha: () -> Float = { 1f },
    backgroundAlpha: () -> Float = { 1f },
    defaultWindowInsetsPadding: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val navSlot: @Composable () -> Unit = {
        when {
            navigationIcon != null -> navigationIcon()
            back != null -> HyperBackButton(onClick = back, contentDescription = backContentDescription)
        }
    }
    GlassTopAppBar(
        title = if (wide) title else compactTitle ?: title,
        largeTitle = title,
        titleAlpha = titleAlpha,
        backgroundAlpha = backgroundAlpha,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        expandable = !wide && title.isNotBlank(),
        modifier = modifier,
        navigationIcon = navSlot,
        actions = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        },
        scrollBehavior = scrollBehavior,
        backdrop = backdrop,
        progressiveBlur = backdrop != null,
        isContentScrolled = isContentScrolled,
    )
}

@Composable
fun HyperTopBar(
    title: String,
    listState: LazyListState,
    scrollBehavior: ScrollBehavior,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    backdrop: LayerBackdrop? = LocalHyperBackdrop.current,
    back: (() -> Unit)? = null,
    backContentDescription: String = "Back",
    compactTitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    // Direct scroll, restored position and accessibility jumps skip nested scroll.
    // Miuix uses collapsedFraction for the large title AND the progressive blur.
    LaunchedEffect(listState, scrollBehavior, wide, title.isNotBlank()) {
        val bar = scrollBehavior.state
        snapshotFlow {
            val distance = when {
                !listState.canScrollBackward -> 0
                listState.firstVisibleItemIndex == 0 -> listState.firstVisibleItemScrollOffset
                else -> (listState.scrollIndicatorState?.scrollOffset ?: listState.firstVisibleItemScrollOffset).coerceAtLeast(1)
            }
            distance to bar.heightOffsetLimit
        }.collect { (distance, limit) ->
            if (!wide && title.isNotBlank() && !scrollBehavior.isPinned && limit < 0f && limit != -Float.MAX_VALUE) {
                if (distance > 0) bar.heightOffset = limit
                // A gesture consumes its own return delta. Only reset an outstanding
                // offset here, preserving a gesture that just collapsed a short page.
                else if (bar.contentOffset < -1f) bar.heightOffset = 0f
            }
            bar.contentOffset = -distance.toFloat()
        }
    }
    HyperTopBar(
        title = title,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        modifier = modifier,
        wide = wide,
        backdrop = backdrop,
        back = back,
        backContentDescription = backContentDescription,
        compactTitle = compactTitle,
        navigationIcon = navigationIcon,
        actions = actions,
    )
}

/**
 * Scroll a list by [distance] pixels, folding an expanded header into the same
 * animation. The distance is relative to the start of the list's content padding.
 */
suspend fun LazyListState.animateHyperScrollBy(scrollBehavior: ScrollBehavior, distance: Float) {
    if (distance <= 0f) return
    scroll {
        val bar = scrollBehavior.state
        val start = bar.heightOffset
        val limit = bar.heightOffsetLimit
        val collapse = if (scrollBehavior.isPinned || limit == -Float.MAX_VALUE) 0f else (start - limit).coerceAtLeast(0f)
        var consumed = 0f
        animate(0f, distance + collapse, animationSpec = tween(360)) { value, _ ->
            if (collapse > 0f) bar.heightOffset = start - value.coerceAtMost(collapse)
            val target = (value - collapse).coerceAtLeast(0f)
            if (target > consumed) consumed += scrollBy(target - consumed)
        }
    }
}

@Composable
fun HyperTopBarIconButton(
    symbol: VariableSymbol,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    mirrorInRtl: Boolean = false,
) {
    val rtl = mirrorInRtl && LocalLayoutDirection.current == LayoutDirection.Rtl
    val painter = rememberSymbolPainter(symbol)
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        modifier = modifier,
        shadow = GlassShadows.Regular,
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            modifier = Modifier.size(28.dp).graphicsLayer {
                scaleX = if (rtl) -1f else 1f
            },
        )
    }
}

@Composable
fun HyperBackButton(
    onClick: () -> Unit,
    contentDescription: String = "Back",
    modifier: Modifier = Modifier,
) {
    HyperTopBarIconButton(
        symbol = MiuixIcons.Symbol.ChevronBackward,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier.testTag("hyper_topbar_back"),
        mirrorInRtl = true,
    )
}

@Composable
fun HyperSearchButton(
    onClick: () -> Unit,
    contentDescription: String = "Search",
    modifier: Modifier = Modifier,
) {
    HyperTopBarIconButton(
        symbol = MiuixIcons.Symbol.Search,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier.testTag("hyper_topbar_search"),
    )
}

@Composable
fun HyperInfoButton(
    onClick: () -> Unit,
    contentDescription: String = "Information",
    modifier: Modifier = Modifier,
) {
    HyperTopBarIconButton(
        symbol = MiuixIcons.Symbol.Info,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier.testTag("hyper_topbar_info"),
    )
}

@Composable
fun HyperShareButton(
    onClick: () -> Unit,
    contentDescription: String = "Share",
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    HyperTopBarIconButton(
        symbol = MiuixIcons.Symbol.Share,
        contentDescription = contentDescription,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.testTag("hyper_topbar_share"),
    )
}
