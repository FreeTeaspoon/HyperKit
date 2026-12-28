package dev.hyperkit.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hyperkit.motion.LocalHyperBlurEnabled
import dev.hyperkit.ui.HyperTopBar
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.*
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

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
    animateBackground: Boolean = true,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    val scrollBehavior = MiuixScrollBehavior()
    val list = rememberLazyListState()
    val scrollProgress by remember {
        derivedStateOf {
            when {
                list.firstVisibleItemIndex > 0 -> 1f
                else -> {
                    val spacer = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "logoSpacer" }
                    if (spacer != null && spacer.size > 0) {
                        (list.firstVisibleItemScrollOffset.toFloat() / spacer.size).coerceIn(0f, 1f)
                    } else 0f
                }
            }
        }
    }
    val colors = MiuixTheme.colorScheme
    val blurEnabled = LocalHyperBlurEnabled.current
    val pageActive = LocalHyperPageActive.current
    val backdrop = if (blurEnabled) rememberLayerBackdrop(backgroundColor = colors.surface) else null
    val contentBackdrop = if (blurEnabled) rememberLayerBackdrop(backgroundColor = colors.surface) else null
    val isDark = colors.surface.luminance() < 0.5f
    val showTitle by remember { derivedStateOf { scrollProgress >= 0.45f } }
    val titleAlpha = animateFloatAsState(if (showTitle) 1f else 0f, tween(200), label = "About title")
    val logoBlurColors = remember(isDark) {
        val entries = if (isDark) {
            listOf(
                BlendColorEntry(Color(0xE6A1A1A1.toInt()), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4DE6E6E6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xFF1AF500.toInt()), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xCC4A4A4A.toInt()), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xFF4F4F4F.toInt()), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xFF1AF200.toInt()), BlurBlendMode.Lab),
            )
        }
        BlurColors(blendColors = entries)
    }

    Scaffold(
        modifier = modifier,
        containerColor = colors.surface,
        topBar = {
            HyperTopBar(
                title = title,
                scrollBehavior = scrollBehavior,
                isContentScrolled = list.canScrollBackward,
                wide = true,
                backdrop = backdrop,
                back = back,
                backContentDescription = backLabel,
                titleAlpha = { titleAlpha.value },
                backgroundAlpha = {
                    if (backdrop == null) {
                        val p = ((scrollProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)
                        1f - (1f - p) * (1f - p)
                    } else 1f
                },
            )
        },
        contentWindowInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val density = LocalDensity.current
        var logoHeight by remember { mutableStateOf(0.dp) }
        val scrollPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            start = innerPadding.calculateStartPadding(layoutDirection),
            end = innerPadding.calculateEndPadding(layoutDirection),
        )
        val hidden by remember { derivedStateOf { scrollProgress >= 0.50f } }
        val bgContent: @Composable BoxScope.() -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size -> logoHeight = with(density) { size.height.toDp() } }
                    .padding(
                        top = scrollPadding.calculateTopPadding() + 92.dp,
                        start = scrollPadding.calculateStartPadding(layoutDirection) + 24.dp,
                        end = scrollPadding.calculateEndPadding(layoutDirection) + 24.dp,
                    )
                    .then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clipToBounds()
                        .graphicsLayer {
                            val p = ((scrollProgress - 0.35f) / 0.15f).coerceIn(0f, 1f)
                            alpha = 1f - p
                            scaleX = 1f - p * 0.05f
                            scaleY = 1f - p * 0.05f
                        },
                ) {
                    mark()
                }
                Text(
                    text = name,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 35.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 5.dp)
                        .graphicsLayer {
                            val p = ((scrollProgress - 0.20f) / 0.15f).coerceIn(0f, 1f)
                            alpha = 1f - p
                            scaleX = 1f - p * 0.05f
                            scaleY = 1f - p * 0.05f
                        }
                        .then(
                            if (contentBackdrop != null) {
                                Modifier.textureBlur(
                                    backdrop = contentBackdrop,
                                    shape = RoundedCornerShape(16.dp),
                                    blurRadius = 100f,
                                    colors = logoBlurColors,
                                    contentBlendMode = BlendMode.DstIn,
                                    enabled = true,
                                )
                            } else Modifier,
                        ),
                )
                Text(
                    text = version,
                    color = colors.onSurfaceVariantSummary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = ((scrollProgress - 0.05f) / 0.15f).coerceIn(0f, 1f)
                            alpha = 1f - p
                            scaleX = 1f - p * 0.05f
                            scaleY = 1f - p * 0.05f
                        },
                )
            }

            LazyColumn(
                state = list,
                overscrollEffect = null,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { offset ->
                        scrollBehavior.state.overscrollOffset = offset
                    })
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    top = scrollPadding.calculateTopPadding(),
                    start = scrollPadding.calculateStartPadding(layoutDirection) + 12.dp,
                    end = scrollPadding.calculateEndPadding(layoutDirection) + 12.dp,
                ),
            ) {
                item(key = "logoSpacer") {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((logoHeight - scrollPadding.calculateTopPadding() + 126.dp).coerceAtLeast(0.dp)),
                    )
                }
                item(key = "details") {
                    Box {
                        Spacer(Modifier.fillParentMaxHeight())
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(bottom = bottomClearance + 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (links.isNotEmpty()) {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    for (link in links) {
                                        ArrowPreference(
                                            title = link.label,
                                            enabled = link.enabled && !link.busy,
                                            onClick = link.onClick,
                                        )
                                    }
                                }
                            }
                            extra()
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
            if (artwork != null) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .then(if (contentBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier)
                            .graphicsLayer { alpha = 1f - scrollProgress },
                        content = artwork,
                    )
                    bgContent()
                }
            } else {
                HyperAboutBackground(
                    dynamicBackground = blurEnabled && animateBackground && pageActive,
                    modifier = Modifier.fillMaxSize(),
                    backdropModifier = if (contentBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier,
                    alpha = { 1f - scrollProgress },
                    content = bgContent,
                )
            }
        }
    }
}
