package dev.hyperkit.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hyperkit.motion.WithoutTextMotion
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Bluetooth
import top.yukonga.miuix.kmp.icon.symbol.ErrorBold
import top.yukonga.miuix.kmp.icon.symbol.NoContent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Native Miuix submit/action button that preserves exact dimensions across idle and submitting
 * states, using the grayed-out disabled fill with a centred 20 dp spinner while [busy] is true.
 */
@Composable
fun HyperSubmitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    primary: Boolean = true,
    submittingContentDescription: String = "$text in progress",
) {
    val colors = if (primary) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors()
    val effectiveEnabled = enabled && !busy
    val textColor = if (effectiveEnabled) colors.contentColor else colors.disabledContentColor
    WithoutTextMotion {
        Button(
            onClick = { if (!busy) onClick() },
            modifier = modifier.then(
                if (busy) Modifier.semantics {
                    contentDescription = submittingContentDescription
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    liveRegion = LiveRegionMode.Polite
                } else Modifier,
            ),
            enabled = effectiveEnabled,
            colors = colors,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = text,
                    color = textColor,
                    fontWeight = FontWeight.Medium,
                    modifier = if (busy) Modifier.graphicsLayer { alpha = 0f } else Modifier,
                )
                if (busy) {
                    InfiniteProgressIndicator(color = colors.disabledContentColor, size = 20.dp)
                }
            }
        }
    }
}

/** Horizontal scrollable 1-tap date pill strip preferred over long dropdowns for 7-14 day pickers. */
@Composable
fun HyperDateStrip(
    dates: List<LocalDate>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    todayLabel: String = "Today",
    tomorrowLabel: String = "Tomorrow",
    locale: Locale = Locale.getDefault(),
    shortDatePattern: String = "d MMM",
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }
    val dayOfWeekFmt = remember(locale) { DateTimeFormatter.ofPattern("EEE", locale) }
    val dayNumFmt = remember(locale, shortDatePattern) { DateTimeFormatter.ofPattern(shortDatePattern, locale) }
    val colors = MiuixTheme.colorScheme

    LaunchedEffect(selectedIndex) {
        if (selectedIndex in dates.indices) {
            listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(dates, key = { _, d -> d.toString() }) { index, date ->
            val isSelected = index == selectedIndex
            val bg by animateColorAsState(
                if (isSelected) colors.primary else colors.surfaceContainer,
                tween(150),
                label = "hyperDateChipBg",
            )
            val fg by animateColorAsState(
                if (isSelected) colors.onPrimary else colors.onSurface,
                tween(150),
                label = "hyperDateChipFg",
            )
            val subFg by animateColorAsState(
                if (isSelected) colors.onPrimary.copy(alpha = 0.82f) else colors.onSurfaceVariantSummary,
                tween(150),
                label = "hyperDateChipSubFg",
            )
            val topLabel = when (date) {
                today -> todayLabel
                today.plusDays(1) -> tomorrowLabel
                else -> date.format(dayOfWeekFmt)
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg)
                    .clickable(role = Role.Tab) {
                        if (!isSelected) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onSelect(index)
                        }
                    }
                    .semantics { selected = isSelected }
                    .defaultMinSize(minWidth = 64.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = topLabel,
                    color = subFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = date.format(dayNumFmt),
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

object HyperEmptyStateSpec {
    val IconSize = 56.dp
    val IconSpacing = 14.dp
    val TextSize = 17.sp
    val TextWeight = FontWeight.Normal
    const val TextAlpha = 0.7f
    val SubtitleSpacing = 6.dp
    val SubtitleSize = 13.sp
    const val SubtitleAlpha = 0.5f
    val ActionSpacing = 16.dp
}

enum class HyperPageStateKind {
    Loading,
    Empty,
    Error,
    Content,
}

const val HyperPageStateFadeInMillis = dev.hyperkit.motion.MutationEnterMillis
const val HyperPageStateFadeOutMillis = dev.hyperkit.motion.MutationExitMillis

fun hyperPageStateTransition(): ContentTransform = ContentTransform(
    targetContentEnter = fadeIn(tween(HyperPageStateFadeInMillis)),
    initialContentExit = fadeOut(tween(HyperPageStateFadeOutMillis)),
    sizeTransform = null,
)

@Composable
fun HyperPageStateHost(
    state: HyperPageStateKind,
    modifier: Modifier = Modifier,
    content: @Composable (HyperPageStateKind) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        transitionSpec = { hyperPageStateTransition() },
        contentAlignment = Alignment.Center,
        label = "hyper-page-state",
    ) { target ->
        content(target)
    }
}

@Composable
fun HyperLoadingState(
    message: String,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 56.dp)
            .semantics(mergeDescendants = true) { contentDescription = message },
        contentAlignment = alignment,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            InfiniteProgressIndicator(size = 20.dp)
            Spacer(Modifier.height(10.dp))
            WithoutTextMotion {
                Text(
                    text = message,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun emptyStateIconWeight(icon: VariableSymbol): Float = when (icon) {
    MiuixIcons.Symbol.Search,
    MiuixIcons.Symbol.Bluetooth,
    -> SymbolWeights.Medium
    else -> icon.defaultWeight
}

@Composable
fun HyperEmptyState(
    title: String,
    message: String = "",
    modifier: Modifier = Modifier,
    icon: VariableSymbol = MiuixIcons.Symbol.NoContent,
    showMessage: Boolean = message.isNotBlank(),
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    alignment: Alignment = Alignment.Center,
    description: String? = null,
) {
    val visibleMessage = message.takeIf { showMessage && it.isNotBlank() }
    val stateDescription = description ?: if (visibleMessage == null) title else "$title, $visibleMessage"
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        contentAlignment = alignment,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 280.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = stateDescription
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = rememberSymbolPainter(
                        symbol = icon,
                        weight = emptyStateIconWeight(icon),
                        defaultSize = HyperEmptyStateSpec.IconSize,
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(HyperEmptyStateSpec.IconSize),
                    tint = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                )
                Spacer(Modifier.height(HyperEmptyStateSpec.IconSpacing))
                Text(
                    text = title,
                    fontSize = HyperEmptyStateSpec.TextSize,
                    fontWeight = HyperEmptyStateSpec.TextWeight,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = HyperEmptyStateSpec.TextAlpha),
                    textAlign = TextAlign.Center,
                )
                if (visibleMessage != null) {
                    Spacer(Modifier.height(HyperEmptyStateSpec.SubtitleSpacing))
                    Text(
                        text = visibleMessage,
                        fontSize = HyperEmptyStateSpec.SubtitleSize,
                        fontWeight = FontWeight.Normal,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = HyperEmptyStateSpec.SubtitleAlpha),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (actionText != null && onAction != null) {
                Spacer(Modifier.height(HyperEmptyStateSpec.ActionSpacing))
                HyperEmptyStateActionButton(text = actionText, onClick = onAction)
            }
        }
    }
}

@Composable
fun HyperErrorState(
    title: String,
    message: String = "",
    modifier: Modifier = Modifier,
    icon: VariableSymbol = MiuixIcons.Symbol.ErrorBold,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    HyperEmptyState(
        title = title,
        message = message,
        modifier = modifier,
        icon = icon,
        showMessage = message.isNotBlank(),
        actionText = actionText,
        onAction = onAction,
    )
}

@Composable
fun HyperEmptyStateActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.72f else 1f,
        animationSpec = tween(90),
        label = "hyper-empty-state-action-alpha",
    )
    val containerColor = GlassDialogButtonDefaults.buttonColors(GlassDialogButtonRole.Normal).color
    Box(
        modifier = modifier
            .glassPress(interactionSource)
            .graphicsLayer { alpha = pressedAlpha }
            .clip(CircleShape)
            .background(containerColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .defaultMinSize(minWidth = 72.dp, minHeight = 36.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}
