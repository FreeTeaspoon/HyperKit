package dev.hyperkit.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hyperkit.motion.LocalHyperBlurEnabled
import dev.hyperkit.ui.HyperTopBar
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HyperAboutScreen(
    name: String,
    version: String,
    mark: @Composable () -> Unit,
    links: List<HyperAction>,
    modifier: Modifier = Modifier,
    title: String = "About",
    back: (() -> Unit)? = null,
    backLabel: String = "Back",
    bottomClearance: Dp = 0.dp,
    artwork: (@Composable BoxScope.() -> Unit)? = null,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    val list = rememberLazyListState()
    val density = LocalDensity.current
    var height by remember { mutableIntStateOf(0) }
    val progress = {
        val spacer = list.layoutInfo.visibleItemsInfo.firstOrNull()
        if (spacer == null) 0f else if (spacer.index != 0) 1f else
            (list.firstVisibleItemScrollOffset.toFloat() / spacer.size.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val hidden by remember { derivedStateOf { progress() >= 0.98f } }
    val colors = MiuixTheme.colorScheme
    val header = if (LocalHyperBlurEnabled.current) rememberLayerBackdrop(backgroundColor = colors.surface) else null
    BoxWithConstraints(modifier.fillMaxSize().background(colors.surface)) {
        val viewport = (maxHeight - WindowInsets.statusBars.asPaddingValues().calculateTopPadding() - 56.dp).coerceAtLeast(0.dp)
        Box(Modifier.matchParentSize().then(if (header == null) Modifier else Modifier.layerBackdrop(header))) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - progress() }) {
                if (artwork != null) artwork() else Box(Modifier.matchParentSize().background(
                    Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.23f), colors.surface, colors.surface)),
                ))
            }
        }
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 76.dp)
                .onSizeChanged { height = it.height }.padding(horizontal = 24.dp)
                .then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier)
                .graphicsLayer {
                    val p = progress()
                    translationY = -p * (size.height + 76.dp.toPx())
                    scaleX = 1f - 0.16f * p
                    scaleY = scaleX
                    alpha = (1f - p * 1.3f).coerceIn(0f, 1f)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            mark()
            Spacer(Modifier.height(16.dp))
            Text(name, style = MiuixTheme.textStyles.title1, textAlign = TextAlign.Center)
            Text(version, color = colors.onSurfaceVariantSummary, textAlign = TextAlign.Center)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 56.dp),
            state = list, contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            item("hero") { Spacer(Modifier.height(with(density) { height.toDp() } + 72.dp)) }
            item("details") {
                Column(Modifier.heightIn(min = viewport).fillMaxWidth().navigationBarsPadding()
                    .padding(bottom = bottomClearance + 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (links.isNotEmpty()) Card {
                        for (link in links) ArrowPreference(
                            title = link.label, enabled = link.enabled && !link.busy, onClick = link.onClick,
                        )
                    }
                    extra()
                }
            }
        }
        HyperTopBar(
            title, MiuixScrollBehavior(), hidden, wide = true, backdrop = header,
            back = back, backContentDescription = backLabel,
            titleAlpha = { ((progress() - 0.55f) / 0.45f).coerceIn(0f, 1f) },
            backgroundAlpha = progress,
        )
    }
}
