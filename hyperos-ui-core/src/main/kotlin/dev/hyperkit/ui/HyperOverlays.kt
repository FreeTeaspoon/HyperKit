package dev.hyperkit.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.hyperkit.motion.LocalHyperBlurEnabled
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Caps a bottom-sheet header label to a safe visual width so Miuix's centered
 * TitleAndActionsRow never collides with the top-left close button on compact screens.
 */
fun safeSheetHeaderTitle(raw: String, maxVisualUnits: Int = 20): String {
    val trimmed = raw.trim().replace(Regex("\\s+"), " ")
    if (trimmed.isEmpty()) return ""
    var units = 0
    val out = StringBuilder(trimmed.length)
    for (ch in trimmed) {
        val w = if (ch.code > 0x2E7F) 2 else 1
        if (units + w > maxVisualUnits) {
            return out.toString().trimEnd() + "\u2026"
        }
        out.append(ch)
        units += w
    }
    return trimmed
}

/**
 * Lazy-mounted OS4 [GlassDialog] that retains its last displayed [title] and [summary]
 * through dismissal so popup text never vanishes before the closing animation finishes.
 */
@Composable
fun HyperDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    backdrop: Backdrop? = LocalHyperBackdrop.current,
    onDismissFinished: (() -> Unit)? = null,
    renderInRootScaffold: Boolean = true,
    content: @Composable () -> Unit,
) {
    var mounted by remember { mutableStateOf(show) }
    var cachedTitle by remember { mutableStateOf(title) }
    var cachedSummary by remember { mutableStateOf(summary) }
    if (show) {
        mounted = true
        cachedTitle = title
        cachedSummary = summary
    }
    if (!mounted) return
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    // Published RC06 hides the keyboard based only on the window inset. That inset
    // can still be zero on a fast close or belong to a different editor. Handle
    // dismissal in the popup, preserving the original controller for its fields.
    CompositionLocalProvider(LocalSoftwareKeyboardController provides null) {
        GlassDialog(
            show = show,
            onDismissRequest = onDismissRequest,
            backdrop = backdrop ?: LocalHyperOverlayBackdrop.current.takeIf { renderInRootScaffold },
            modifier = modifier.onFocusChanged { focused = it.hasFocus }.focusGroup(),
            renderInRootScaffold = renderInRootScaffold,
            title = cachedTitle,
            summary = cachedSummary,
            onDismissFinished = {
                if (!show) {
                    mounted = false
                    cachedTitle = null
                    cachedSummary = null
                    onDismissFinished?.invoke()
                }
            },
        ) {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                LaunchedEffect(show) {
                    if (!show && focused) keyboard?.hide()
                }
                content()
            }
        }
    }
}

/**
 * Attach the result to the first editable field inside [HyperDialog].
 * Reopening during dismissal must request the keyboard even if focus never left.
 * The dialog owns keyboard dismissal. Clearing focus here can reset the keyboard layout.
 */
@Composable
fun rememberHyperDialogFocusRequester(show: Boolean): FocusRequester {
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(show) {
        if (show && requester.requestFocus()) keyboard?.show()
    }
    return requester
}

/**
 * Typed item-retaining OS4 dialog: keeps the last non-null [item] rendered throughout
 * dismissal and releases it only in [onDismissFinished].
 */
@Composable
fun <T : Any> HyperItemDialog(
    item: T?,
    onDismissRequest: () -> Unit,
    title: @Composable (T) -> String,
    summary: (@Composable (T) -> String?)? = null,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = LocalHyperBackdrop.current,
    content: @Composable (T) -> Unit,
) {
    val show = item != null
    var retained by remember { mutableStateOf(item) }
    if (item != null) retained = item
    val active = retained ?: return
    HyperDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = title(active),
        summary = summary?.invoke(active),
        backdrop = backdrop,
        onDismissFinished = {
            if (item == null) retained = null
        },
    ) {
        content(active)
    }
}

/**
 * Keep both actions equally wide. Reserve space for the actual labels at the user's
 * font scale, stacking only if even compact padding cannot fit both short verbs.
 */
@Composable
fun HyperDialogActions(
    cancelText: String,
    confirmText: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmRole: GlassDialogButtonRole = GlassDialogButtonRole.Primary,
    confirmEnabled: Boolean = true,
) {
    val measurer = rememberTextMeasurer()
    val style = MiuixTheme.textStyles.button
    val gap = 12.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widest = maxOf(
            measurer.measure(cancelText, style, maxLines = 1).size.width,
            measurer.measure(confirmText, style, maxLines = 1).size.width,
        )
        val fits = with(LocalDensity.current) {
            (constraints.maxWidth - gap.roundToPx()) / 2 >= widest + 2 * ActionPadding.roundToPx()
        }
        if (fits) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                HyperDialogAction(cancelText, onCancel, Modifier.weight(1f), role = GlassDialogButtonRole.Normal)
                HyperDialogAction(confirmText, onConfirm, Modifier.weight(1f), enabled = confirmEnabled, role = confirmRole)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                HyperDialogAction(confirmText, onConfirm, Modifier.fillMaxWidth(), enabled = confirmEnabled, role = confirmRole)
                HyperDialogAction(cancelText, onCancel, Modifier.fillMaxWidth(), role = GlassDialogButtonRole.Normal)
            }
        }
    }
}

private val ActionPadding = 8.dp

@Composable
fun HyperDialogAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Primary,
) {
    val haptic = LocalHapticFeedback.current
    GlassDialogButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        modifier = modifier,
        enabled = enabled,
        role = role,
        insideMargin = PaddingValues(horizontal = ActionPadding),
    ) {
        Text(text, style = MiuixTheme.textStyles.button, maxLines = 1)
    }
}

/**
 * A retained sheet for screens that own their scrolling, header controls or backdrop.
 * Apply the supplied padding to the scrolling content. Prefer [HyperBottomSheet]
 * for standard lists with a close button.
 */
@Composable
fun HyperSheetLayout(
    show: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    backdrop: Backdrop? = LocalHyperBackdrop.current,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    insideMargin: DpSize = GlassBottomSheetDefaults.InsideMargin,
    scrollOffset: (() -> Float)? = null,
    progressiveBlur: Boolean = scrollOffset != null,
    enableWindowDim: Boolean = true,
    renderInRootScaffold: Boolean = true,
    material: GlassMaterial = GlassBottomSheetDefaults.material(),
    containerColor: Color = if (
        (backdrop != null || (renderInRootScaffold && LocalHyperOverlayBackdrop.current != null)) && isRuntimeShaderSupported()
    ) {
        MiuixTheme.colorScheme.background
    } else {
        GlassBottomSheetDefaults.containerColor()
    },
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    var mounted by remember { mutableStateOf(show) }
    var retainedTitle by remember { mutableStateOf(title) }
    if (show) {
        mounted = true
        retainedTitle = title
    }
    if (!mounted) return
    GlassBottomSheet(
        show = show, onDismissRequest = onDismissRequest, modifier = modifier,
        title = retainedTitle,
        backdrop = backdrop ?: LocalHyperOverlayBackdrop.current.takeIf { renderInRootScaffold },
        startAction = startAction, endAction = endAction,
        insideMargin = insideMargin, scrollOffset = scrollOffset, progressiveBlur = progressiveBlur,
        enableWindowDim = enableWindowDim, renderInRootScaffold = renderInRootScaffold,
        material = material, containerColor = containerColor,
        onDismissFinished = {
            if (!show) {
                mounted = false
                retainedTitle = null
                onDismissFinished?.invoke()
            }
        },
        content = content,
    )
}

/**
 * Lazy-mounted scrolling OS4 [GlassBottomSheet] with progressive header blur and
 * automatic header width capping so the centered label never collides with the top-left close button.
 *
 * Pass a short category label to [title] and any long dynamic title to [detailTitle] (or inside
 * your first card).
 */
@Composable
fun HyperBottomSheet(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    detailTitle: String? = null,
    backdrop: LayerBackdrop? = LocalHyperBackdrop.current,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var mounted by remember { mutableStateOf(show) }
    var cachedTitle by remember { mutableStateOf(safeSheetHeaderTitle(title)) }
    var cachedDetailTitle by remember { mutableStateOf(detailTitle) }
    if (show) {
        mounted = true
        cachedTitle = safeSheetHeaderTitle(title)
        cachedDetailTitle = detailTitle
    }
    if (!mounted) return
    val scroll = rememberScrollState()
    val closeLabel = stringResource(android.R.string.cancel)
    val closePainter = rememberSymbolPainter(MiuixIcons.Symbol.Close1)
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop ?: LocalHyperOverlayBackdrop.current,
        title = cachedTitle,
        progressiveBlur = true,
        insideMargin = DpSize(0.dp, 0.dp),
        startAction = {
            GlassIconButton(
                onClick = onDismissRequest,
                modifier = Modifier.padding(start = 12.dp).testTag("hyper_sheet_close"),
            ) {
                Icon(closePainter, closeLabel, Modifier.size(28.dp))
            }
        },
        onDismissFinished = {
            if (!show) {
                mounted = false
                cachedDetailTitle = null
                onDismissFinished?.invoke()
            }
        },
        scrollOffset = { scroll.value.toFloat() },
    ) { headerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(top = headerPadding.calculateTopPadding())
                .padding(horizontal = 12.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            cachedDetailTitle?.takeIf { it.isNotBlank() }?.let { fullTitle ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    Text(
                        text = fullTitle,
                        style = MiuixTheme.textStyles.title4,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            content()
        }
    }
}

/**
 * Typed item-retaining OS4 bottom sheet: keeps [item] rendered throughout the slide-down
 * exit animation so the sheet height never collapses to 0 dp mid-close.
 */
@Composable
fun <T : Any> HyperItemBottomSheet(
    item: T?,
    title: @Composable (T) -> String,
    onDismissRequest: () -> Unit,
    detailTitle: (@Composable (T) -> String?)? = null,
    backdrop: LayerBackdrop? = LocalHyperBackdrop.current,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    val show = item != null
    var retained by remember { mutableStateOf(item) }
    if (item != null) retained = item
    val active = retained ?: return
    HyperBottomSheet(
        show = show,
        title = title(active),
        onDismissRequest = onDismissRequest,
        detailTitle = detailTitle?.invoke(active),
        backdrop = backdrop,
        onDismissFinished = {
            if (item == null) retained = null
        },
    ) {
        content(active)
    }
}

/** Default OS4 floating search surface triggered from a top-bar [HyperSearchButton]. */
@Composable
fun HyperSearchOverlay(
    expanded: Boolean,
    label: String,
    onDismissRequest: () -> Unit,
    results: LazyListScope.(String) -> Unit,
) {
    val searchListState = rememberLazyListState()
    val blurEnabled = LocalHyperBlurEnabled.current
    val searchIcon = remember { MiuixIcons.Symbol.Search.toImageVector() }
    val closeIcon = remember { MiuixIcons.Symbol.Close1.toImageVector() }
    val barSpace = GlassSearchOverlayDefaults.BarHeight + GlassSearchOverlayDefaults.VerticalPadding * 2
    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding + 8.dp,
        label = label,
        scrollOffset = {
            when {
                searchListState.layoutInfo.totalItemsCount == 0 -> 0f
                searchListState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                else -> searchListState.firstVisibleItemScrollOffset.toFloat()
            }
        },
        topInsets = WindowInsets.statusBars,
        blurEnabled = blurEnabled,
        searchIcon = searchIcon,
        closeIcon = closeIcon,
    ) { query ->
        LaunchedEffect(query) {
            if (searchListState.firstVisibleItemIndex != 0 || searchListState.firstVisibleItemScrollOffset != 0) {
                searchListState.scrollToItem(0)
            }
        }
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
        LazyColumn(
            state = searchListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusBarTop + barSpace + 8.dp,
                bottom = navBottom + 24.dp,
            ),
        ) {
            results(query)
        }
    }
}
