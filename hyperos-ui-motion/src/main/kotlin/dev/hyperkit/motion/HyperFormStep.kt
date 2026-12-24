package dev.hyperkit.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * Animate stages of one form. Use a typed navigation entry for a new task.
 * Pass a stable stage key (never a draft, timer or busy flag). Render from the
 * supplied stage and disable its actions when [active] is false during exit.
 */
@Composable
fun <T> HyperFormStep(
    step: T,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(stage: T, active: Boolean) -> Unit,
) {
    AnimatedContent(
        targetState = step,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(tween(180, delayMillis = 70)) + slideInVertically(tween(220)) { it / 12 })
                .togetherWith(fadeOut(tween(110)))
                .using(SizeTransform { _, _ -> tween(220) })
        },
        label = "HyperFormStep",
    ) { stage ->
        val active = stage == step
        Column(Modifier.activeDuringTransition(active)) { content(stage, active) }
    }
}

/** An outgoing snapshot remains drawable but cannot receive input or be announced twice. */
internal fun Modifier.activeDuringTransition(active: Boolean): Modifier =
    if (active) this else clearAndSetSemantics {}.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
