package dev.hyperkit.ui

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
import kotlin.math.abs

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
    SyncHyperTopBarScroll(
        listState = listState,
        scrollBehavior = scrollBehavior,
        expandable = !wide && title.isNotBlank(),
        collapseOnDirectScroll = false,
    )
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

@Composable
fun HyperTopBar(
    title: String,
    gridState: LazyGridState,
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
    SyncHyperTopBarScroll(
        gridState = gridState,
        scrollBehavior = scrollBehavior,
        expandable = !wide && title.isNotBlank(),
        collapseOnDirectScroll = false,
    )
    HyperTopBar(
        title = title,
        scrollBehavior = scrollBehavior,
        isContentScrolled = gridState.canScrollBackward,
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

@Composable
fun HyperTopBar(
    title: String,
    scrollState: ScrollState,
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
    SyncHyperTopBarScroll(
        scrollState = scrollState,
        scrollBehavior = scrollBehavior,
        expandable = !wide && title.isNotBlank(),
        collapseOnDirectScroll = false,
    )
    HyperTopBar(
        title = title,
        scrollBehavior = scrollBehavior,
        isContentScrolled = scrollState.canScrollBackward,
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

@Composable
fun SyncHyperTopBarScroll(
    listState: LazyListState,
    scrollBehavior: ScrollBehavior,
    expandable: Boolean = true,
    collapseOnDirectScroll: Boolean = true,
) {
    SyncHyperTopBarScroll(
        scrollBehavior = scrollBehavior,
        canScrollBackward = { listState.canScrollBackward },
        scrollDistancePx = {
            when {
                !listState.canScrollBackward -> 0f
                listState.firstVisibleItemIndex == 0 -> listState.firstVisibleItemScrollOffset.toFloat()
                else -> (listState.scrollIndicatorState?.scrollOffset ?: listState.firstVisibleItemScrollOffset)
                    .coerceAtLeast(1)
                    .toFloat()
            }
        },
        isScrollInProgress = { listState.isScrollInProgress },
        interactionSource = listState.interactionSource,
        expandable = expandable,
        collapseOnDirectScroll = collapseOnDirectScroll,
    )
}

@Composable
fun SyncHyperTopBarScroll(
    gridState: LazyGridState,
    scrollBehavior: ScrollBehavior,
    expandable: Boolean = true,
    collapseOnDirectScroll: Boolean = true,
) {
    SyncHyperTopBarScroll(
        scrollBehavior = scrollBehavior,
        canScrollBackward = { gridState.canScrollBackward },
        scrollDistancePx = {
            when {
                !gridState.canScrollBackward -> 0f
                gridState.firstVisibleItemIndex == 0 -> gridState.firstVisibleItemScrollOffset.toFloat()
                else -> (gridState.scrollIndicatorState?.scrollOffset ?: gridState.firstVisibleItemScrollOffset)
                    .coerceAtLeast(1)
                    .toFloat()
            }
        },
        isScrollInProgress = { gridState.isScrollInProgress },
        interactionSource = gridState.interactionSource,
        expandable = expandable,
        collapseOnDirectScroll = collapseOnDirectScroll,
    )
}

@Composable
fun SyncHyperTopBarScroll(
    scrollState: ScrollState,
    scrollBehavior: ScrollBehavior,
    expandable: Boolean = true,
    collapseOnDirectScroll: Boolean = true,
) {
    SyncHyperTopBarScroll(
        scrollBehavior = scrollBehavior,
        canScrollBackward = { scrollState.canScrollBackward },
        scrollDistancePx = { scrollState.value.toFloat() },
        isScrollInProgress = { scrollState.isScrollInProgress },
        interactionSource = scrollState.interactionSource,
        expandable = expandable,
        collapseOnDirectScroll = collapseOnDirectScroll,
    )
}

/**
 * Synchronizes [scrollBehavior] with direct programmatic scroll jumps, restored positions,
 * and programmatic returns to the top without fighting finger drags, flings, or short pages
 * collapsed intentionally by hand.
 *
 * When paired with `GlassTopAppBar` (or [HyperTopBar]), pass `collapseOnDirectScroll = false`
 * so `GlassTopAppBar` remains the single owner of animated collapse while this helper keeps
 * `contentOffset` accurate and expands the bar on programmatic returns to offset 0.
 */
@Composable
fun SyncHyperTopBarScroll(
    scrollBehavior: ScrollBehavior,
    canScrollBackward: () -> Boolean,
    scrollDistancePx: () -> Float,
    isScrollInProgress: () -> Boolean,
    interactionSource: InteractionSource? = null,
    expandable: Boolean = true,
    collapseOnDirectScroll: Boolean = true,
) {
    val currentCanScrollBackward by rememberUpdatedState(canScrollBackward)
    val currentScrollDistancePx by rememberUpdatedState(scrollDistancePx)
    val currentIsScrollInProgress by rememberUpdatedState(isScrollInProgress)
    LaunchedEffect(scrollBehavior, expandable, collapseOnDirectScroll, interactionSource) {
        val bar = scrollBehavior.state
        var initialized = false
        var previousScrolled = false
        var activeDrags = 0
        var sawDragInScroll = false
        var animTarget = Float.NaN
        var animJob: Job? = null

        if (interactionSource != null) {
            launch {
                interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is DragInteraction.Start -> {
                            activeDrags++
                            sawDragInScroll = true
                            animJob?.cancel()
                            animTarget = Float.NaN
                        }
                        is DragInteraction.Stop, is DragInteraction.Cancel -> {
                            activeDrags = (activeDrags - 1).coerceAtLeast(0)
                        }
                    }
                }
            }
        }

        fun animateHeightOffset(target: Float) {
            if (animJob?.isActive == true && abs(animTarget - target) < 0.5f) return
            if (abs(bar.heightOffset - target) <= 0.5f) {
                animJob?.cancel()
                animTarget = Float.NaN
                bar.heightOffset = target
                return
            }
            animTarget = target
            animJob?.cancel()
            animJob = launch {
                var lastWritten = bar.heightOffset
                try {
                    AnimationState(initialValue = lastWritten).animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ) {
                        if (abs(bar.heightOffset - lastWritten) > 0.5f) {
                            cancelAnimation()
                            return@animateTo
                        }
                        bar.heightOffset = value
                        lastWritten = bar.heightOffset
                    }
                } finally {
                    if (abs(animTarget - target) < 0.5f) animTarget = Float.NaN
                }
            }
        }

        snapshotFlow {
            val scrolled = currentCanScrollBackward()
            val distance = if (scrolled) currentScrollDistancePx().coerceAtLeast(1f) else 0f
            TopBarScrollSyncSnapshot(
                scrolled = scrolled,
                distance = distance,
                scrolling = currentIsScrollInProgress(),
                limit = bar.heightOffsetLimit,
            )
        }.collect { snap ->
            val dragged = activeDrags > 0
            if (dragged) {
                sawDragInScroll = true
            }
            val canCollapse = expandable && !scrollBehavior.isPinned &&
                snap.limit < 0f && snap.limit != -Float.MAX_VALUE
            if (canCollapse) {
                if (snap.scrolled) {
                    if (collapseOnDirectScroll && bar.heightOffset > snap.limit + 0.5f) {
                        if (!initialized) {
                            animJob?.cancel()
                            animTarget = Float.NaN
                            bar.heightOffset = snap.limit
                        } else if (!dragged) {
                            animateHeightOffset(snap.limit)
                        }
                    }
                } else if (previousScrolled && !sawDragInScroll && bar.heightOffset < -0.5f) {
                    animateHeightOffset(0f)
                }
                initialized = true
            }
            bar.contentOffset = -snap.distance
            previousScrolled = snap.scrolled
            if (!snap.scrolling && !dragged) {
                sawDragInScroll = false
            }
        }
    }
}

private data class TopBarScrollSyncSnapshot(
    val scrolled: Boolean,
    val distance: Float,
    val scrolling: Boolean,
    val limit: Float,
)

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
