package dev.hyperkit.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.createChildTransition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Authoritative app-level toggle for Nexio content blur across all motion primitives. */
val LocalHyperBlurEnabled = compositionLocalOf { true }

private const val TextCrossfadeMillis = 320
private const val TextBlurAttackMillis = 140
private const val TextBlurReattackMinMillis = 40
private const val TextBlurReleaseMillis = 180
private const val TextHeightTweenMillis = 150
private const val MaxTextTransitions = 48
private val TextBlurRadius = 8.dp
private val ExpansionBlurRadius = 8.dp
private val IncomingLabelHeight = HorizontalAlignmentLine(::maxOf)
private var activeTextTransitions = 0

/** Critically-damped height spring matching the HyperOS / Nexio motion contract. */
val ExpansionHeightSpring = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 420f,
    visibilityThreshold = IntSize.VisibilityThreshold,
)

/**
 * Wraps [NavTransitions.MiuixDefault] with higher [opaqueDepth] so depth-2+ pops never
 * tear down and rebuild the root shell, while draw-culling entries beyond relativeDepth > 1f.
 */
val HyperNavTransition: NavTransition = object : NavTransition {
    private val delegate = NavTransitions.MiuixDefault
    override val opaqueDepth: Float = 4f
    override fun Modifier.transformEntry(scope: NavTransitionScope): Modifier =
        delegate.run { transformEntry(scope) }.drawWithContent {
            if (scope.relativeDepth <= 1f) drawContent()
        }
    override fun Modifier.transformContent(scope: NavTransitionScope): Modifier =
        delegate.run { transformContent(scope) }
    override fun handlesCornerClip(scope: NavTransitionScope): Boolean =
        delegate.handlesCornerClip(scope)
}

/** Marker wrapper for rapidly changing values (timers, busy buttons) that must remain sharp. */
@Composable
fun WithoutTextMotion(content: @Composable () -> Unit) = content()

private class TextMotionState(initialText: String) {
    var settled: String = initialText
    var restingHeight: Int? = null
    val measureRestingLabel = Modifier.onSizeChanged { restingHeight = it.height }
    var active: ActiveTextMotion? = null
}

private class ActiveTextMotion(initialText: String) {
    var current by mutableStateOf(initialText)
    var settled by mutableStateOf(initialText)
    var layers by mutableStateOf(emptyMap<String, Float>())
    var hasBlurTrack by mutableStateOf(false)
    val crossfade by lazy { Animatable(1f) }
    val blur by lazy { Animatable(0f) }
}

/**
 * Nexio plain-text blur crossfade: 320 ms crossfade, 140 ms attack / 180 ms release 8 dp
 * TileMode.Decal blur with 3x LayerOutsets, 150 ms height tween, and zero allocations at rest.
 */
@Composable
fun BlurMotionText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = MiuixTheme.textStyles.main,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    BlurMotionText(text, modifier, textAlign) { value, mod ->
        Text(
            text = value,
            modifier = mod,
            color = color,
            style = style,
            fontWeight = fontWeight,
            textAlign = if (textAlign == TextAlign.Unspecified) null else textAlign,
        )
    }
}

/**
 * Animate a custom text renderer while retaining its style, wrapping and overflow rules.
 * Render each label directly so a host text interceptor does not call itself recursively.
 */
@Composable
fun BlurMotionText(
    text: String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Unspecified,
    render: @Composable (String, Modifier) -> Unit,
) {
    val state = remember { TextMotionState(text) }
    val existing = state.active
    if (existing == null) {
        if (text == state.settled) {
            render(text, modifier.then(state.measureRestingLabel))
            return
        }
        state.active = ActiveTextMotion(state.settled)
    }
    val motion = checkNotNull(state.active)
    val blurEnabled = LocalHyperBlurEnabled.current
    if (text == motion.settled && motion.current == motion.settled && motion.layers.isEmpty() && !motion.hasBlurTrack) {
        render(text, modifier.then(state.measureRestingLabel))
        return
    }

    LaunchedEffect(text) {
        if (text != motion.current) {
            val crossfade = motion.crossfade
            val progress = if (motion.layers.isEmpty()) 1f else crossfade.value
            val weights = motion.layers.mapValues { (_, alpha) -> alpha * (1f - progress) }.toMutableMap()
            weights[motion.current] = weights.getOrDefault(motion.current, 0f) + progress
            val animateBlur = blurEnabled && activeTextTransitions < MaxTextTransitions
            if (animateBlur) activeTextTransitions++
            try {
                crossfade.snapTo(0f)
                motion.layers = weights.filterValues { it > 0.01f }
                motion.current = text
                coroutineScope {
                    launch {
                        crossfade.animateTo(1f, tween(TextCrossfadeMillis, easing = FastOutSlowInEasing))
                        motion.layers = emptyMap()
                    }
                    if (animateBlur) {
                        val blur = motion.blur
                        motion.hasBlurTrack = true
                        val initialBlur = blur.value
                        if (initialBlur < 1f) {
                            val attack = ((1f - initialBlur) * TextBlurAttackMillis).roundToInt()
                                .coerceIn(TextBlurReattackMinMillis, TextBlurAttackMillis)
                            val easing = if (initialBlur > 0f) LinearOutSlowInEasing else FastOutSlowInEasing
                            blur.animateTo(1f, tween(attack, easing = easing))
                        }
                        blur.animateTo(0f, tween(TextBlurReleaseMillis, easing = FastOutSlowInEasing))
                    } else if (motion.hasBlurTrack) {
                        motion.blur.snapTo(0f)
                    }
                    motion.hasBlurTrack = false
                }
            } finally {
                if (animateBlur) activeTextTransitions--
            }
        } else {
            motion.layers = emptyMap()
            motion.hasBlurTrack = false
        }
        motion.settled = text
        state.settled = text
    }

    val outgoing = motion.layers
    Layout(
        modifier = modifier.then(TextMotionSizeElement(state)).then(
            if (blurEnabled && motion.hasBlurTrack) Modifier.graphicsLayer {
                applyMotionBlur(TextBlurRadius, motion.blur.value)
            } else Modifier,
        ),
        content = {
            outgoing.forEach { (value, weight) ->
                if (value != motion.current) {
                    render(
                        value,
                        Modifier.clearAndSetSemantics { }.graphicsLayer { alpha = weight * (1f - motion.crossfade.value) },
                    )
                }
            }
            render(motion.current, if (outgoing.isEmpty()) Modifier else Modifier.graphicsLayer {
                val progress = motion.crossfade.value
                alpha = outgoing.getOrDefault(motion.current, 0f) * (1f - progress) + progress
            })
        },
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(constraints) }
        val width = labels.maxOf { it.width }
        val height = labels.maxOf { it.height }
        layout(width, height, alignmentLines = mapOf(IncomingLabelHeight to labels.last().height)) {
            labels.forEach { label ->
                val freeWidth = width - label.width
                val x = when (textAlign) {
                    TextAlign.Center -> freeWidth / 2
                    TextAlign.Right -> freeWidth
                    TextAlign.End -> if (layoutDirection == LayoutDirection.Ltr) freeWidth else 0
                    TextAlign.Start, TextAlign.Unspecified -> if (layoutDirection == LayoutDirection.Rtl) freeWidth else 0
                    else -> 0
                }
                label.place(x, 0)
            }
        }
    }
}

private data class TextMotionSizeElement(val state: TextMotionState) : ModifierNodeElement<TextMotionSizeNode>() {
    override fun create() = TextMotionSizeNode(state)
    override fun update(node: TextMotionSizeNode) { node.state = state }
}

private class TextMotionSizeNode(var state: TextMotionState) : Modifier.Node(), LayoutModifierNode {
    private var heightAnimation: Animatable<Float, *>? = null
    private var targetHeight: Int? = null
    private var animationJob: Job? = null

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val child = measurable.measure(constraints)
        val incomingHeight = child[IncomingLabelHeight]
        val measuredHeight = if (incomingHeight >= 0) incomingHeight else child.height
        val previousHeight = targetHeight ?: state.restingHeight
        targetHeight = measuredHeight
        if (previousHeight != null && previousHeight != measuredHeight) {
            val animation = heightAnimation ?: Animatable(previousHeight.toFloat()).also { heightAnimation = it }
            animationJob?.cancel()
            animationJob = coroutineScope.launch {
                animation.animateTo(measuredHeight.toFloat(), tween(TextHeightTweenMillis))
            }
        }
        val height = heightAnimation?.value?.roundToInt() ?: measuredHeight
        return layout(child.width, constraints.constrainHeight(height)) { child.placeRelative(0, 0) }
    }

    override fun onReset() {
        animationJob?.cancel()
        heightAnimation = null
        targetHeight = null
    }
}

/** Shared Nexio in-place vertical reveal with 8 dp Decal blur clearing and zero rest allocations. */
@Composable
fun PreferenceExpansion(
    visible: Boolean,
    alignment: Alignment.Vertical = Alignment.Top,
    blur: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    var mounted by remember { mutableStateOf(visible) }
    val transitionState = remember { MutableTransitionState(visible) }
    if (visible) mounted = true
    if (!mounted) return
    transitionState.targetState = visible
    val visibility = rememberTransition(transitionState, label = "PreferenceExpansion")
    PreferenceExpansion(
        visibility = visibility,
        contentModifier = visibility.preferenceExpansionLayer(blur),
        alignment = alignment,
        clip = !blur,
        content = content,
    )
}

@Composable
fun PreferenceExpansion(
    visibility: Transition<Boolean>,
    contentModifier: Modifier,
    alignment: Alignment.Vertical = Alignment.Top,
    clip: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    visibility.AnimatedVisibility(
        visible = { it },
        enter = expandVertically(ExpansionHeightSpring, expandFrom = alignment, clip = clip),
        exit = shrinkVertically(ExpansionHeightSpring, shrinkTowards = alignment, clip = clip),
    ) {
        Column(modifier = contentModifier, content = content)
    }
}

@Composable
fun Transition<Boolean>.preferenceExpansionLayer(blur: Boolean): Modifier {
    val blurEnabled = blur && LocalHyperBlurEnabled.current
    val opacity = animateFloat(
        transitionSpec = { tween(if (targetState) 180 else 140) },
        label = "PreferenceExpansionOpacity",
    ) { if (it) 1f else 0f }
    val clarity = if (blurEnabled) animateFloat(
        transitionSpec = { tween(if (targetState) 300 else 140, easing = FastOutSlowInEasing) },
        label = "PreferenceExpansionBlur",
    ) { if (it) 1f else 0f } else null
    val effectVisible by remember(opacity, clarity) {
        derivedStateOf { opacity.value != 1f || (clarity?.value ?: 1f) != 1f }
    }
    return if (effectVisible) Modifier.graphicsLayer {
        alpha = opacity.value
        applyMotionBlur(ExpansionBlurRadius, if (alpha > 0f) 1f - (clarity?.value ?: 1f) else 0f)
    } else Modifier
}

private fun GraphicsLayerScope.applyMotionBlur(maxRadius: Dp, fraction: Float) {
    val radius = maxRadius.toPx() * fraction
    if (radius > 0.01f) {
        val halo = maxRadius * 3
        outsets = LayerOutsets(left = halo, top = halo, right = halo, bottom = halo)
        renderEffect = BlurEffect(radius, radius, TileMode.Decal)
    } else {
        outsets = LayerOutsets.Zero
        renderEffect = null
    }
}

/** Retains departing keyed rows in their old slot so insert, delete, and toggle play Nexio blur motion. */
class RevealList<T, K>(
    val entries: List<T>,
    private val membership: Transition<Set<K>>,
    private val animated: Boolean,
) {
    @OptIn(ExperimentalTransitionApi::class)
    @Composable
    fun Row(key: K, inline: Boolean = false, content: @Composable () -> Unit) {
        if (!animated) {
            content()
            return
        }
        val visible = membership.createChildTransition(label = "RowMembership") { key in it }
        val layer = visible.preferenceExpansionLayer(blur = true)
        if (inline) {
            visible.AnimatedVisibility(
                visible = { it },
                enter = expandHorizontally(ExpansionHeightSpring, expandFrom = Alignment.Start, clip = false),
                exit = shrinkHorizontally(ExpansionHeightSpring, shrinkTowards = Alignment.Start, clip = false),
            ) { Box(layer) { content() } }
        } else {
            PreferenceExpansion(visible, layer, clip = false) { content() }
        }
    }

    @OptIn(ExperimentalTransitionApi::class)
    @Composable
    fun Group(content: @Composable () -> Unit) {
        if (!animated) {
            if (entries.isNotEmpty()) content()
            return
        }
        val visible = membership.createChildTransition(label = "GroupMembership") { it.isNotEmpty() }
        PreferenceExpansion(visible, visible.preferenceExpansionLayer(blur = true), clip = false) { content() }
    }
}

/**
 * Tracks logical row membership for Nexio reveal motion.
 *
 * [ready] is intentionally required with no default value: pass `loaded != null` on async screens
 * so initial data arrival settles without replaying entrance animations, and pass `true` for
 * synchronous local lists.
 */
@Composable
fun <T, K> rememberRevealList(
    entries: List<T>,
    ready: Boolean,
    keyOf: (T) -> K,
): RevealList<T, K> {
    val keys: Set<K> = remember(entries) { entries.mapTo(linkedSetOf(), keyOf) }
    var seeded by remember { mutableStateOf(ready) }
    var baselineKeys by remember { mutableStateOf(if (ready) keys else emptySet()) }
    var animated by remember { mutableStateOf(false) }

    if (!seeded && ready) {
        seeded = true
        baselineKeys = keys
    } else if (seeded && !animated && keys != baselineKeys) {
        animated = true
    }

    val membership = updateTransition(keys, label = "VisibleRows")
    var previous by remember { mutableStateOf(entries) }
    val displayed = if (!animated || (membership.currentState == keys && !membership.isRunning)) {
        entries
    } else {
        remember(entries, previous) {
            entries.toMutableList().apply {
                previous.forEachIndexed { index, entry ->
                    if (keyOf(entry) !in keys) add(index.coerceAtMost(size), entry)
                }
            }
        }
    }
    SideEffect { previous = displayed }
    return remember(displayed, membership, animated) { RevealList(displayed, membership, animated) }
}

/** Shared OS4 inline disclosure chevron (22 dp Symbol.ChevronForward, +90° closed to -90° open). */
@Composable
fun HyperDisclosureChevron(expanded: Boolean, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val target = if (expanded) -90f else 90f
    val rotation by animateFloatAsState(if (rtl) -target else target, tween(200), label = "hyperDisclosureChevron")
    Icon(
        painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
        contentDescription = null,
        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        modifier = modifier.size(22.dp).graphicsLayer {
            scaleX = if (rtl) -1f else 1f
            rotationZ = rotation
        },
    )
}
