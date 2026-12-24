package dev.hyperkit.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import dev.hyperkit.motion.MutationContent
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** A single editor. The host owns dismissal, persistence and any server error.
 * A new [sessionKey] identifies a different record. Drafts stay in memory only.
 * [validateAsync] must be nonblocking and return a localized error or null.
 */
@Composable
fun HyperTextInputDialog(
    show: Boolean,
    title: String,
    initialValue: String,
    cancelText: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    label: String = title,
    maxLength: Int = 256,
    allowBlank: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    inputFilter: (String) -> String = { it },
    validate: (String) -> String? = { null },
    validateAsync: (suspend (String) -> String?)? = null,
    errorMessage: String? = null,
    confirmEnabled: Boolean = true,
    onDismissFinished: () -> Unit = {},
    sessionKey: Any? = Unit,
) {
    require(maxLength >= 0)
    HyperDialog(show, onDismiss, modifier, title, summary, onDismissFinished = onDismissFinished) {
        // Keep the last draft while closing, then start fresh even on an interrupted exit.
        var session by remember { mutableStateOf(sessionKey) }
        var opening by remember { mutableIntStateOf(0) }
        var visible by remember { mutableStateOf(show) }
        if (show && !visible) opening++
        visible = show
        if (show) session = sessionKey
        var field by remember(session, opening) {
            mutableStateOf(TextFieldValue(initialValue, TextRange(initialValue.length)))
        }
        val draft = field.text
        val invalid = if (draft.isNotBlank()) validate(draft) else null
        val eligible = invalid == null && draft.length <= maxLength && (allowBlank || draft.isNotBlank())
        var edited by remember(session, opening, errorMessage) { mutableStateOf(false) }
        var submitted by remember(session, opening, confirmEnabled, errorMessage) { mutableStateOf(false) }
        val check by rememberUpdatedState(validateAsync)
        var pending by remember(session, opening, draft, eligible, validateAsync != null) {
            mutableStateOf(eligible && validateAsync != null)
        }
        var remote by remember(session, opening, draft, eligible, validateAsync != null) { mutableStateOf<String?>(null) }
        LaunchedEffect(session, opening, draft, show, eligible, validateAsync != null) {
            if (show && pending) {
                delay(150)
                remote = check?.invoke(draft)
                pending = false
            }
        }
        val message = invalid ?: remote ?: errorMessage?.takeUnless { edited }
        // Guard input immediately, but keep the last visible frame through the exit.
        // In particular a successful submit must not gray out the action on its way down.
        val eligibleNow = confirmEnabled && eligible && !pending && remote == null
        var presentation by remember { mutableStateOf(EditorPresentation(cancelText, confirmText, label, eligibleNow, message)) }
        if (show) presentation = EditorPresentation(cancelText, confirmText, label, eligibleNow, message)
        val enabled = show && eligibleNow && !submitted
        val haptics = LocalHapticFeedback.current
        fun submit(ime: Boolean) {
            if (!enabled || submitted || draft != field.text) return
            submitted = true
            if (ime) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onConfirm(draft)
        }
        val focus = rememberHyperDialogFocusRequester(show)
        GlassTextField(
            value = field,
            onValueChange = { next ->
                val filtered = inputFilter(next.text)
                if (show && (filtered.length <= maxLength || filtered.length < field.text.length)) {
                    if (filtered != field.text) {
                        edited = true
                        submitted = false
                    }
                    field = if (next.text == filtered) next else TextFieldValue(filtered, TextRange(filtered.length))
                }
            },
            label = presentation.label,
            useLabelAsPlaceholder = true,
            singleLine = true,
            keyboardOptions = keyboardOptions.copy(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit(true) }),
            visualTransformation = visualTransformation,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        MutationContent(presentation.error, contentKey = { it != null }) { text ->
            if (text != null) Text(
                text, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp).semantics { error(text); liveRegion = LiveRegionMode.Polite },
            )
        }
        Spacer(Modifier.height(12.dp))
        HyperDialogActions(
            presentation.cancel, presentation.confirm, { if (show) onDismiss() }, { submit(false) },
            modifier = if (show) Modifier else Modifier.clearAndSetSemantics {},
            confirmEnabled = presentation.enabled,
        )
    }
}


private data class EditorPresentation(
    val cancel: String, val confirm: String, val label: String, val enabled: Boolean, val error: String?,
)
