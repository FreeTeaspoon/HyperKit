package dev.hyperkit.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.hyperkit.ui.HyperEmptyState
import dev.hyperkit.ui.HyperSearchOverlay
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class HyperSetting(
    val id: String,
    val title: String,
    val section: String = "",
    val keywords: List<String> = emptyList(),
)

private fun String.terms() = trim().split(Regex("\\s+")).filter(String::isNotEmpty)

/** Only index settings available to the current user. Preserve page order within each rank. */
fun List<HyperSetting>.searchSettings(query: String): List<HyperSetting> {
    val terms = query.terms()
    if (terms.isEmpty()) return this
    return filter { setting ->
        terms.all { term ->
            setting.title.contains(term, true) || setting.section.contains(term, true) ||
                setting.keywords.any { it.contains(term, true) }
        }
    }.sortedBy { if (it.title.startsWith(query.trim(), true)) 0 else 1 }
}

private fun String.mark(query: String, color: Color) = buildAnnotatedString {
    val value = this@mark
    append(value)
    for (term in query.terms()) {
        var offset = value.indexOf(term, ignoreCase = true)
        while (offset >= 0) {
            addStyle(SpanStyle(color, fontWeight = FontWeight.Bold), offset, offset + term.length)
            offset = value.indexOf(term, offset + term.length, true)
        }
    }
}

@Composable
fun HyperSettingsSearch(
    expanded: Boolean,
    settings: List<HyperSetting>,
    label: String,
    emptyText: String,
    onDismiss: () -> Unit,
    onSelect: (HyperSetting) -> Unit,
) {
    require(settings.distinctBy { it.id }.size == settings.size)
    HyperSearchOverlay(expanded, label, onDismiss) { query ->
        val results = settings.searchSettings(query)
        if (results.isEmpty()) item { HyperEmptyState(emptyText) }
        items(results, key = { it.id }) { setting ->
            val colors = MiuixTheme.colorScheme
            Column(Modifier.fillMaxWidth().clickable {
                onDismiss()
                onSelect(setting)
            }.padding(horizontal = 24.dp, vertical = 14.dp)) {
                Text(setting.title.mark(query, colors.primary), style = MiuixTheme.textStyles.main)
                if (setting.section.isNotBlank()) Text(
                    setting.section.mark(query, colors.primary),
                    color = colors.onSurfaceVariantSummary, style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
    }
}

/** Match the destination's current list, including any headings. Pass the index after navigation. */
@Composable
fun rememberHyperSettingHighlight(
    targetId: String?,
    index: Int,
    list: LazyListState,
    onConsumed: () -> Unit,
): String? {
    var highlight by remember { mutableStateOf<String?>(null) }
    val consumed by rememberUpdatedState(onConsumed)
    LaunchedEffect(targetId, index, list) {
        highlight = null
        if (targetId == null || index < 0) return@LaunchedEffect
        list.animateScrollToItem(index)
        highlight = targetId
        delay(1200)
        highlight = null
        consumed()
    }
    return highlight
}

@Composable
fun Modifier.hyperSettingHighlight(active: Boolean): Modifier {
    val color by animateColorAsState(
        if (active) MiuixTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
        tween(230), label = "Setting highlight",
    )
    return background(color)
}
