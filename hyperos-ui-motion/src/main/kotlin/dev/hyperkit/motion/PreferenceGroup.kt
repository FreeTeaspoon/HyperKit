package dev.hyperkit.motion

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun <K> retainedOrderChanged(previous: List<K>, current: List<K>): Boolean {
    if (previous == current || previous.size < 2 || current.size < 2) return false
    val retained = current.toSet().intersect(previous.toSet())
    return previous.filter { it in retained } != current.filter { it in retained }
}

/** Track positions even before the first reorder. Membership changes already move
 * adjacent rows through HyperKit's reveal, so those offsets should follow it directly. */
@Composable
fun <K> rememberRowReorder(keys: List<K>): Boolean {
    var previous by remember { mutableStateOf(keys) }
    val reordered = remember(keys) { retainedOrderChanged(previous, keys) }
    SideEffect { previous = keys }
    return reordered
}

/**
 * Draw lazy rows as slices of a single rounded card. Each group needs a unique [contentType]
 * and stable [key] strings within it. Use [rememberRowReorder] for sortable groups, or leave
 * [reorder] null for groups whose order stays fixed. Supply the parent list's [state].
 */
fun <T, K> LazyListScope.revealingPreferenceGroup(
    rows: RevealList<T, K>,
    state: LazyListState,
    contentType: String,
    key: (T) -> K,
    reorder: Boolean? = null,
    horizontalPadding: Dp = 12.dp,
    cornerRadius: Dp = 16.dp,
    bottomGap: Dp = 6.dp,
    content: @Composable (T) -> Unit,
) {
    if (rows.entries.isEmpty()) return
    fun itemKey(entry: T) = "$contentType:${key(entry)}"
    val firstKey = itemKey(rows.entries.first())
    val lastKey = itemKey(rows.entries.last())
    items(rows.entries.size, key = { itemKey(rows.entries[it]) }, contentType = { contentType }) { index ->
        val entry = rows.entries[index]
        val rowKey = itemKey(entry)
        val fill = MiuixTheme.colorScheme.surfaceContainer
        val rowClipPath = remember { Path() }
        val placement = if (reorder == null) Modifier else Modifier.animateItem(
            fadeInSpec = null,
            placementSpec = if (reorder) spring(stiffness = 420f) else snap(),
            fadeOutSpec = null,
        )
        Box(
            placement.fillMaxWidth()
                .padding(horizontal = horizontalPadding)
                .drawWithCache {
                    val visible = state.layoutInfo.visibleItemsInfo
                    val offset = visible.firstOrNull { it.key == rowKey }?.offset ?: 0
                    val first = visible.firstOrNull { it.key == firstKey }
                    val last = visible.firstOrNull { it.key == lastKey }
                    val radius = cornerRadius.toPx()
                    // An offscreen end continues beyond this slice with a straight edge.
                    val top = first?.let { (it.offset - offset).toFloat() } ?: -radius
                    val bottom = last?.let { (it.offset + it.size - offset).toFloat() }
                        ?: (size.height + radius)
                    rowClipPath.rewind()
                    rowClipPath.addRoundRect(RoundRect(0f, top, size.width, bottom, CornerRadius(radius)))
                    onDrawWithContent {
                        clipRect {
                            drawPath(rowClipPath, fill)
                            clipPath(rowClipPath) { this@onDrawWithContent.drawContent() }
                        }
                    }
                },
        ) {
            rows.Row(key(entry)) { content(entry) }
        }
    }
    item("group-gap:$contentType", contentType = "group-gap") {
        rows.Group { Spacer(Modifier.height(bottomGap)) }
    }
}
