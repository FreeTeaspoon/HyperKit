package dev.hyperkit.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hyperkit.motion.HyperFormStep
import dev.hyperkit.motion.LocalHyperBlurEnabled
import dev.hyperkit.ui.HyperBackButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class HyperSetupStep(
    val id: String,
    val title: String,
    val message: String,
    val next: HyperAction,
    val alternative: HyperAction? = null,
    val illustration: @Composable () -> Unit = {},
    val body: @Composable ColumnScope.(active: Boolean) -> Unit = {},
)

/** Host controls first-run persistence, permission requests, skip rules and system Back. */
@Composable
fun HyperOnboarding(
    step: HyperSetupStep,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Back",
) {
    val surface = MiuixTheme.colorScheme.surface
    val page = if (LocalHyperBlurEnabled.current) rememberLayerBackdrop(backgroundColor = surface) else null
    val density = LocalDensity.current
    var footer by remember { mutableIntStateOf(0) }
    Box(modifier.fillMaxSize().background(surface)) {
        Box(Modifier.fillMaxSize().then(if (page == null) Modifier else Modifier.layerBackdrop(page))) {
            // Keep a snapshot of the outgoing page. Busy state and live drafts never key the animation.
            HyperFormStep(step.id, Modifier.fillMaxSize()) { id, active ->
                var snapshot by remember(id) { mutableStateOf(step) }
                if (active) SideEffect { snapshot = step }
                val shown = if (active) step else snapshot
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                        .padding(top = 72.dp, bottom = with(density) { footer.toDp() } + 24.dp)
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    shown.illustration()
                    Text(shown.title, style = MiuixTheme.textStyles.title1, textAlign = TextAlign.Center)
                    if (shown.message.isNotBlank()) Text(
                        shown.message, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, textAlign = TextAlign.Center,
                    )
                    shown.body(this, active)
                }
            }
        }
        if (onBack != null) HyperBackButton(onBack, backLabel, Modifier.statusBarsPadding().padding(12.dp))
        HyperWorkflowActions(
            step.next, Modifier.align(Alignment.BottomCenter).onSizeChanged { footer = it.height }, step.alternative, page,
        )
    }
}
