package dev.hyperkit.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hyperkit.motion.LocalHyperBlurEnabled
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/** True when the enclosing [HyperNavigation] page is the active destination. */
val LocalHyperPageActive = compositionLocalOf { true }

data class HyperDestination(val id: String, val item: GlassNavigationItem)

/** Controlled primary tabs. Apply the selected ID synchronously in [onSelect].
 * A swipe owns the indicator until it settles. A tap targets a destination immediately.
 * Keep the bar outside the pager. Include bottomClearance in each scroll container.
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
    val ids = destinations.map { it.id }
    val index = ids.indexOf(selected)
    require(index >= 0 && ids.distinct().size == ids.size)
    val items = destinations.map { it.item }
    val pager = rememberPagerState(initialPage = index) { ids.size }
    val fling = PagerDefaults.flingBehavior(pager, snapAnimationSpec = PagerNavigationSpringSpec)
    val notify by rememberUpdatedState(onSelect)
    var retarget by remember { mutableIntStateOf(0) }
    var previousIds by remember { mutableStateOf(ids) }
    // Each request owns its completion flag. Cancelling a spring may briefly expose
    // its intermediate page, which must never replace a newer selection.
    var navigating by remember(selected, ids, retarget) { mutableStateOf(true) }
    LaunchedEffect(selected, ids, retarget) {
        try {
            if (ids != previousIds) {
                previousIds = ids
                pager.scrollToPage(index)
            } else if (pager.currentPage != index || pager.currentPageOffsetFraction != 0f || pager.isScrollInProgress) {
                pager.springAnimateToPage(index)
            }
        } finally {
            navigating = false
        }
    }
    LaunchedEffect(pager, selected, ids, retarget) {
        // Accessibility and non-touch paging can settle without a drag callback.
        snapshotFlow { if (navigating || pager.isScrollInProgress) null else pager.settledPage }
            .collect { page ->
                if (page != null && page in ids.indices && page != index) notify(ids[page])
            }
    }
    val active = if (navigating) index else pager.currentPage.coerceIn(ids.indices)
    val select: (Int) -> Unit = { target ->
        if (target in ids.indices) {
            if (target != index) notify(ids[target])
            else if (!navigating && pager.isScrollInProgress) retarget++
        }
    }
    val page = if (LocalHyperBlurEnabled.current) rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface) else null
    val currentContent by rememberUpdatedState(content)
    val pagerHost = remember {
        movableContentOf<Modifier, Dp, Int> { pagerModifier, bottomClearance, currentActive ->
            HorizontalPager(
                state = pager,
                key = { ids[it] },
                modifier = pagerModifier.pagerGestureOverride(pager, fling),
                userScrollEnabled = false,
                pageNestedScrollConnection = PagerGestureNestedScrollConnection,
                flingBehavior = fling,
                verticalAlignment = Alignment.Top,
                beyondViewportPageCount = minOf(2, ids.lastIndex),
                overscrollEffect = null,
            ) { position ->
                val isPageActive = position == currentActive
                val guard = if (isPageActive) Modifier else Modifier.clearAndSetSemantics {}
                CompositionLocalProvider(LocalHyperPageActive provides isPageActive) {
                    Box(guard.fillMaxSize()) { currentContent(ids[position], bottomClearance) }
                }
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val wide = maxWidth >= railBreakpoint
        if (wide) {
            val rail = GlassNavigationRailDefaults.ExpandedWidth + GlassNavigationRailDefaults.Margin * 2
            pagerHost(
                Modifier
                    .fillMaxSize()
                    .then(if (page == null) Modifier else Modifier.layerBackdrop(page))
                    .padding(start = rail),
                0.dp,
                active,
            )
            GlassNavigationRail(items, active, select, page, showToggle = false)
        } else {
            Scaffold(
                containerColor = MiuixTheme.colorScheme.surface,
                bottomBar = {
                    GlassNavigationBar(
                        items = items,
                        selectedIndex = active,
                        onSelect = select,
                        backdrop = page,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                },
            ) { scaffoldPadding ->
                pagerHost(
                    Modifier
                        .fillMaxSize()
                        .then(if (page == null) Modifier else Modifier.layerBackdrop(page)),
                    scaffoldPadding.calculateBottomPadding(),
                    active,
                )
            }
        }
    }
}
