package dev.hyperkit.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

const val MutationEnterMillis = 150
const val MutationExitMillis = 120

/** A short fade for a control. Disable resizing for fixed action slots. */
@Composable
fun MutationVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    resize: Boolean = true,
    content: @Composable () -> Unit,
) {
    val enter = fadeIn(tween(MutationEnterMillis))
    val exit = fadeOut(tween(MutationExitMillis))
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (resize) enter + expandVertically(tween(MutationEnterMillis), expandFrom = Alignment.Top) else enter,
        exit = if (resize) exit + shrinkVertically(tween(MutationExitMillis), shrinkTowards = Alignment.Top) else exit,
    ) { content() }
}

/** Resize and crossfade only when the structural [contentKey] changes. Render the supplied state. */
@Composable
fun <T> MutationContent(
    state: T,
    modifier: Modifier = Modifier,
    contentKey: (T) -> Any? = { it },
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        transitionSpec = {
            ContentTransform(
                fadeIn(tween(MutationEnterMillis)),
                fadeOut(tween(MutationExitMillis)),
                sizeTransform = SizeTransform { _, _ -> tween(MutationEnterMillis) },
            )
        },
        contentKey = contentKey,
        label = "MutationContent",
    ) { content(it) }
}

// Scope the snapshot to the mounted slot. Once the exit settles, forget the old value.
@Composable
private fun <T : Any> RetainedValue(
    value: T?,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    var last by remember { mutableStateOf(value) }
    if (value != null) SideEffect { last = value }
    val displayed = value ?: last ?: return
    Column(modifier.activeDuringTransition(value != null)) { content(displayed) }
}

/**
 * Expand an optional row, retaining its last value through collapse. Include conditional
 * padding inside [content]. Gate actions on live state and redact sensitive values immediately.
 */
@Composable
fun <T : Any> PreferenceValueExpansion(
    value: T?,
    alignment: Alignment.Vertical = Alignment.Top,
    blur: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    PreferenceExpansion(visible = value != null, alignment = alignment, blur = blur) {
        RetainedValue(value, content = content)
    }
}

/** Horizontal counterpart to [PreferenceValueExpansion]. Measure the full child during exit. */
@Composable
fun <T : Any> InlineMetadata(
    value: T?,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val present = value != null
    val state = remember { MutableTransitionState(present) }
    state.targetState = present
    if (!present && !state.currentState && state.isIdle) return
    val transition = rememberTransition(state, label = "InlineMetadata")
    val layer = transition.preferenceExpansionLayer(blur = true)
    transition.AnimatedVisibility(
        visible = { it },
        modifier = modifier,
        enter = expandIn(ExpansionHeightSpring, expandFrom = Alignment.CenterStart, clip = false),
        exit = shrinkOut(ExpansionHeightSpring, shrinkTowards = Alignment.CenterStart, clip = false),
    ) {
        RetainedValue(value, layer, content)
    }
}

/**
 * Coordinate two optional slots. The first arrival and last departure resize the entire
 * row from/to [emptyHeight]. While populated, only changed slots and their gap move.
 * The trailing slot measures first, leaving the leading slot the remaining width.
 * Pass null for absent content, including an empty collection. [leadingContent] receives
 * whether the displayed row includes the trailing slot so it can choose an overflow limit.
 */
@Composable
fun <L : Any, T : Any> HyperMetadataRow(
    leading: L?,
    trailing: T?,
    modifier: Modifier = Modifier,
    emptyHeight: Dp = 0.dp,
    topPadding: Dp = 0.dp,
    spacing: Dp = 6.dp,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    leadingContent: @Composable (leading: L, hasTrailing: Boolean) -> Unit,
    trailingContent: @Composable (T) -> Unit,
) {
    MutationContent(
        state = leading to trailing,
        modifier = modifier.fillMaxWidth(),
        contentKey = { (left, right) -> left == null && right == null },
    ) { (first, second) ->
        if (first == null && second == null) {
            Spacer(Modifier.fillMaxWidth().animateContentSize(ExpansionHeightSpring).height(emptyHeight))
        } else {
            val gap by animateDpAsState(
                if (first != null && second != null) spacing else 0.dp,
                spring(stiffness = 420f), label = "Metadata gap",
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = topPadding)
                    .activeDuringTransition(leading != null || trailing != null),
                horizontalArrangement = horizontalArrangement,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InlineMetadata(first, Modifier.weight(1f, fill = false)) { leadingContent(it, second != null) }
                Spacer(Modifier.width(gap))
                InlineMetadata(second) {
                    Box(Modifier.animateContentSize(ExpansionHeightSpring)) { trailingContent(it) }
                }
            }
        }
    }
}

/**
 * A compact keyed row with an optional overflow indicator. Use stable, unique [keyOf]
 * values and put any width limits on the individual chips. [overflow] receives the hidden count.
 */
@Composable
fun <T, K> HyperChipRow(
    items: List<T>,
    limit: Int,
    keyOf: (T) -> K,
    modifier: Modifier = Modifier,
    spacing: Dp = 6.dp,
    overflow: @Composable (Int) -> Unit,
    chip: @Composable (T) -> Unit,
) {
    require(limit > 0) { "The visible chip limit must be positive" }
    InlineMetadata(items.takeIf { it.isNotEmpty() }, modifier) { displayed ->
        val visible = displayed.take(limit)
        val rows = rememberRevealList(visible, ready = true, keyOf = keyOf)
        Row(verticalAlignment = Alignment.CenterVertically) {
            rows.entries.forEachIndexed { index, item ->
                val id = keyOf(item)
                key(id) {
                    rows.Row(id, inline = true) {
                        val gap by animateDpAsState(
                            if (index == 0) 0.dp else spacing, spring(stiffness = 420f), label = "Chip gap",
                        )
                        Box(Modifier.padding(start = gap).animateContentSize(ExpansionHeightSpring)) { chip(item) }
                    }
                }
            }
            InlineMetadata((displayed.size - visible.size).takeIf { it > 0 }) { count ->
                Box(Modifier.padding(start = spacing).animateContentSize(ExpansionHeightSpring)) { overflow(count) }
            }
        }
    }
}
