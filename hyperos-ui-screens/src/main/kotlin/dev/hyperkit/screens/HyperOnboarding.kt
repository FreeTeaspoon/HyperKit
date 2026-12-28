package dev.hyperkit.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hyperkit.motion.LocalHyperBlurEnabled
import dev.hyperkit.ui.HyperBackButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.nav.core.*
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

enum class HyperSetupStyle { Welcome, Form, Ready }

data class HyperSetupStep(
    val id: String,
    val title: String,
    val message: String,
    val next: HyperAction,
    val alternative: HyperAction? = null,
    val illustration: @Composable () -> Unit = {},
    val body: @Composable ColumnScope.(active: Boolean) -> Unit = {},
)

private sealed interface SetupRoute : NavKey {
    data object Welcome : SetupRoute
    data object Content : SetupRoute
}

/** Draw an original soft horizon. The two fields move only during entry or a step change. */
@Composable
private fun SetupHorizon(style: HyperSetupStyle) {
    val amount = animateFloatAsState(
        if (style == HyperSetupStyle.Form) 0f else 1f, tween(270), label = "Horizon",
    )
    val phase = animateFloatAsState(
        if (style == HyperSetupStyle.Ready) 1f else 0f, tween(600), label = "Light direction",
    )
    val surface = MiuixTheme.colorScheme.surface
    Canvas(Modifier.fillMaxSize()) {
        val p = amount.value
        drawRect(surface)
        if (p == 0f) return@Canvas
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xff071338), .36f to Color(0xff1647A0), .76f to Color(0xff547AFE),
                1f to Color(0xff192955),
            ),
            alpha = p,
        )
        val left = Offset(w * (.16f + phase.value * .66f), h * .76f)
        val right = Offset(w - left.x, h * .59f)
        drawRect(Brush.radialGradient(listOf(Color(0xff44EEFF), Color.Transparent), left, h * .54f), alpha = .79f * p)
        drawRect(Brush.radialGradient(listOf(Color(0xffCE9AFF), Color.Transparent), right, h * .49f), alpha = .83f * p)
    }
}

/** Suppress outgoing actions without changing their rendered appearance. */
internal fun Modifier.retiring(retired: Boolean) = if (!retired) this else clearAndSetSemantics {}.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

@Composable
private fun Modifier.setupFocus(amount: State<Float>): Modifier {
    val blur = LocalHyperBlurEnabled.current
    return graphicsLayer {
        val radius = (1f - amount.value) * 8.dp.toPx()
        outsets = LayerOutsets.Zero
        renderEffect = if (blur && radius >= .5f && amount.value > 0.001f) {
            BlurEffect(radius, radius, TileMode.Decal)
        } else null
    }
}

/** The host owns consent, OS permission requests, initial route and completion persistence. */
@Composable
fun HyperOnboarding(
    step: HyperSetupStep,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Back",
) = HyperOnboarding(step, HyperSetupStyle.Form, modifier, onBack, backLabel)

@Composable
fun HyperOnboarding(
    step: HyperSetupStep,
    style: HyperSetupStyle,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Back",
) {
    val circular = style == HyperSetupStyle.Welcome && step.alternative == null && step.next.enabled && !step.next.busy
    val surface = MiuixTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    val expansionColor = if (dark) Color(0xFF192538) else Color(0xFFEFF5FF)
    val navCornerRadius = rememberNavSystemCornerRadius()
    val backStack = remember {
        if (circular) navBackStackOf(SetupRoute.Welcome)
        else navBackStackOf(SetupRoute.Welcome, SetupRoute.Content)
    }
    var lastWelcome by remember { mutableStateOf(step to style) }
    var lastContent by remember { mutableStateOf(step to style) }
    if (circular) lastWelcome = step to style else lastContent = step to style

    LaunchedEffect(circular) {
        if (circular) {
            while (backStack.size > 1) backStack.removeLastOrNull()
        } else if (backStack.lastOrNull() != SetupRoute.Content) {
            backStack.add(SetupRoute.Content)
        }
    }

    Box(modifier.fillMaxSize()) {
        NavDisplay(
            backStack = backStack,
            onBack = {
                onBack?.invoke()
            },
            transition = NavTransitions.expansion(
                containerColor = expansionColor,
                cornerRadius = 48.dp,
            ),
            enablePredictiveBack = onBack != null && !circular,
            effects = NavDisplayEffects(
                enableCornerClip = true,
                cornerClipRadius = navCornerRadius,
                cornerClipMode = NavCornerClipMode.Leading,
                dimAmount = 0.28f,
                blockInputDuringTransition = true,
                backdropColor = Color.Unspecified,
            ),
        ) {
            entry<SetupRoute.Welcome>(swipeDismiss = NavSwipeDirection.None) {
                val navTransition = LocalNavTransitionScope.current
                val isTop = circular && backStack.lastOrNull() == SetupRoute.Welcome
                SetupPage(
                    step = if (circular) step else lastWelcome.first,
                    style = if (circular) style else lastWelcome.second,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = if (navTransition.isRunning) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                        }
                        .retiring(!isTop),
                    expansionColor = expansionColor,
                )
            }
            entry<SetupRoute.Content>(swipeDismiss = NavSwipeDirection.None) {
                val isTop = !circular && backStack.lastOrNull() == SetupRoute.Content
                SetupPage(
                    step = if (!circular) step else lastContent.first,
                    style = if (!circular) style else lastContent.second,
                    modifier = Modifier
                        .fillMaxSize()
                        .retiring(!isTop),
                    expansionColor = expansionColor,
                )
            }
        }
        if (onBack != null) {
            HyperBackButton(onBack, backLabel, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp))
        }
    }
}

@Composable
private fun SetupPage(
    step: HyperSetupStep,
    style: HyperSetupStyle,
    modifier: Modifier,
    expansionColor: Color,
) {
    val surface = MiuixTheme.colorScheme.surface
    val page = if (LocalHyperBlurEnabled.current) rememberLayerBackdrop(backgroundColor = surface) else null
    val density = LocalDensity.current
    val transition = updateTransition(step.id to style, label = "Setup")
    val spec = tween<Float>(270, easing = FastOutSlowInEasing)
    var footer by remember { mutableIntStateOf(0) }
    Box(modifier.fillMaxSize().background(surface)) {
        Box(Modifier.fillMaxSize().then(if (page == null) Modifier else Modifier.layerBackdrop(page))) {
            SetupHorizon(style)
            transition.AnimatedContent(
                transitionSpec = {
                    (fadeIn(spec) + scaleIn(spec, initialScale = .985f))
                        .togetherWith(fadeOut(spec) + scaleOut(spec, targetScale = .985f))
                        .using(null)
                },
            ) { (id, pageStyle) ->
                val active = id == step.id && pageStyle == style
                var snapshot by remember(id) { mutableStateOf(step) }
                if (active) SideEffect { snapshot = step }
                val shown = if (active) step else snapshot
                val focus = this.transition.animateFloat(transitionSpec = { spec }, label = "Step focus") {
                    if (it == EnterExitState.Visible) 1f else 0f
                }
                val hero = pageStyle != HyperSetupStyle.Form
                val foreground = if (hero) Color.White else MiuixTheme.colorScheme.onSurface
                BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().retiring(!active).setupFocus(focus)) {
                    val top = if (hero) maxHeight * .28f else (maxHeight * .15f).coerceIn(72.dp, 142.dp)
                    Column(
                        Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical()
                            .verticalScroll(rememberScrollState(), overscrollEffect = null)
                            .padding(
                                top = top,
                                bottom = with(density) { footer.toDp() } + 32.dp,
                            )
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        shown.illustration()
                        Text(
                            shown.title,
                            style = MiuixTheme.textStyles.title1,
                            fontSize = if (hero) 36.sp else 32.sp,
                            lineHeight = 42.sp,
                            color = foreground,
                            textAlign = TextAlign.Center,
                        )
                        if (shown.message.isNotBlank()) Text(
                            shown.message,
                            color = if (hero) Color.White else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 410.dp),
                        )
                        shown.body(this, active)
                    }
                }
            }
        }
        transition.AnimatedContent(
            modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { footer = it.height },
            contentAlignment = Alignment.BottomCenter,
            transitionSpec = { (fadeIn(tween(180, 90)) togetherWith fadeOut(tween(110))).using(null) },
        ) { (id, pageStyle) ->
            val active = id == step.id && pageStyle == style
            var snapshot by remember(id) { mutableStateOf(step) }
            if (active) SideEffect { snapshot = step }
            val shown = if (active) step else snapshot
            val action = shown.next
            val guard = Modifier.retiring(!active)
            if (pageStyle == HyperSetupStyle.Welcome && action.enabled && !action.busy && shown.alternative == null) {
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                Box(
                    modifier = guard
                        .navigationBarsPadding()
                        .padding(bottom = 44.dp)
                        .size(96.dp)
                        .navTransitionSource(
                            route = SetupRoute.Content,
                            cornerRadius = 48.dp,
                            containerColor = expansionColor,
                            shape = CircleShape,
                            sourceKey = "hyperkit-onboarding-welcome-circle",
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassFloatingActionButton(
                        onClick = { if (active) action.onClick() },
                        backdrop = page,
                        size = 96.dp,
                        fill = Color.White.copy(alpha = .24f),
                        shadow = null,
                        material = GlassTopAppBarDefaults.buttonMaterial().copy(
                            third = GlassColorLayer(Color(0x44204d91), GlassColorBlendMode.SrcOver),
                        ),
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                            contentDescription = action.label,
                            tint = Color.White,
                            modifier = Modifier.size(42.dp).graphicsLayer { scaleX = if (rtl) -1f else 1f },
                        )
                    }
                }
            } else {
                WorkflowActions(action, guard, shown.alternative, page, finish = pageStyle == HyperSetupStyle.Ready)
            }
        }
    }
}

/**
 * Keep the main screen mounted while a setup step is shown. Pass null to finish.
 * The last step stays visible during the handoff, with its actions retired.
 */
@Composable
fun HyperOnboardingHost(
    step: HyperSetupStep?,
    style: HyperSetupStyle = HyperSetupStyle.Form,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Back",
    content: @Composable () -> Unit,
) {
    val transition = updateTransition(step != null, label = "Setup handoff")
    val depth = transition.animateFloat(transitionSpec = {
        if (targetState) tween(310) else tween(700, easing = Easing { t ->
            if (t >= 1f) 1f else 1f - kotlin.math.exp(-6.825f * t) *
                (kotlin.math.cos(7.98f * t) + .855f * kotlin.math.sin(7.98f * t))
        })
    }, label = "Page depth") { if (it) 1f else 0f }
    val opacity = transition.animateFloat(transitionSpec = {
        if (targetState) tween(260) else tween(230, delayMillis = 60, easing = LinearOutSlowInEasing)
    }, label = "Home opacity") { if (it) 0f else 1f }
    val blur = LocalHyperBlurEnabled.current
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().retiring(step != null).graphicsLayer {
            val amount = depth.value
            alpha = opacity.value
            scaleX = 1f + .36f * amount
            scaleY = scaleX
            val radius = 8.dp.toPx() * amount
            renderEffect = if (blur && radius >= .5f && amount < .99f) BlurEffect(radius, radius, TileMode.Decal) else null
        }) { content() }
        transition.AnimatedVisibility(
            visible = { it },
            enter = fadeIn(tween(200)) + scaleIn(tween(310), initialScale = .9f),
            exit = fadeOut(tween(360, easing = LinearOutSlowInEasing)) + scaleOut(tween(360), targetScale = .80f),
        ) {
            val focus = this.transition.animateFloat(transitionSpec = { tween(360) }, label = "Exit focus") {
                if (it == EnterExitState.PostExit) 0f else 1f
            }
            var last by remember { mutableStateOf(step to style) }
            if (step != null) SideEffect { last = step to style }
            val shown = step ?: last.first ?: return@AnimatedVisibility
            HyperOnboarding(shown, if (step == null) last.second else style, Modifier.retiring(step == null).setupFocus(focus), onBack, backLabel)
        }
    }
}
