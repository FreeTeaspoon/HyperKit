package dev.hyperkit.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.getContainingUFile
import org.jetbrains.uast.kotlin.KotlinUNamedExpression

class HyperUiDetector : Detector(), SourceCodeScanner {

    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UCallExpression::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler = object : UElementHandler() {
        override fun visitCallExpression(node: UCallExpression) {
            val filePkg = node.getContainingUFile()?.packageName.orEmpty()
            if (filePkg == "dev.hyperkit" || filePkg.startsWith("dev.hyperkit.")) {
                return
            }

            val name = node.methodName ?: return
            when (name) {
                "GlassDialog", "GlassBottomSheet", "GlassTopAppBar" -> checkRawOverlay(context, node, name)
                "buttonColorsPrimary", "buttonColors" -> checkDisabledColorOverride(context, node)
                "getSharedPreferences" -> checkPrefsInComposition(context, node)
            }
        }
    }

    private fun checkRawOverlay(context: JavaContext, node: UCallExpression, name: String) {
        val resolved = node.resolve()
        if (resolved != null) {
            val fqn = resolved.containingClass?.let { context.evaluator.getQualifiedName(it) }.orEmpty()
            if (fqn.isNotEmpty() && !fqn.startsWith("top.yukonga.miuix.")) return
        }
        val message = when (name) {
            "GlassDialog" ->
                "Use `HyperItemDialog` or `HyperDialog` instead of raw `GlassDialog` so dialog title and body remain visible until `onDismissFinished`."
            "GlassBottomSheet" ->
                "Use `HyperItemBottomSheet` or `HyperBottomSheet` instead of raw `GlassBottomSheet` for retained exit height, progressive blur, and safe header clearance."
            else ->
                "Use `HyperTopBar` instead of raw `GlassTopAppBar` so trailing action icons keep the required 8 dp gap."
        }
        context.report(RAW_OVERLAY_USAGE, node, context.getLocation(node), message)
    }

    private fun checkDisabledColorOverride(context: JavaContext, node: UCallExpression) {
        val resolved = node.resolve()
        val mapped = if (resolved != null) {
            context.evaluator.computeArgumentMapping(node, resolved).values.any { it.name == "disabledColor" }
        } else {
            false
        }
        val namedInSource = node.sourcePsi?.text?.contains(Regex("""\bdisabledColor\s*=""")) == true
        if (!mapped && !namedInSource) return
        context.report(
            DISABLED_COLOR_OVERRIDE,
            node,
            context.getLocation(node),
            "Do not override `disabledColor` on Miuix submit buttons. Use `HyperSubmitButton(busy = ...)` so busy states keep the grayed-out disabled fill with a centred 20 dp spinner.",
        )
    }

    private fun checkPrefsInComposition(context: JavaContext, node: UCallExpression) {
        var current: UElement? = node.uastParent
        while (current != null) {
            if (current is ULambdaExpression) {
                val parentCall = current.uastParent as? UCallExpression
                val parentName = parentCall?.methodName.orEmpty()
                if (parentName in SAFE_SIDE_EFFECT_CALLS || parentName.startsWith("on") || parentName == "remember") {
                    return
                }
                if (current.uastParent is KotlinUNamedExpression) {
                    val argName = (current.uastParent as KotlinUNamedExpression).name.orEmpty()
                    if (argName.startsWith("on") || argName == "calculation") return
                }
            }
            if (current is UMethod) {
                val isComposable = current.uAnnotations.any {
                    val fq = it.qualifiedName.orEmpty()
                    fq == "androidx.compose.runtime.Composable" || fq.endsWith(".Composable")
                }
                if (isComposable) {
                    context.report(
                        PREFS_IN_COMPOSITION,
                        node,
                        context.getLocation(node),
                        "Avoid calling `getSharedPreferences` directly inside `@Composable`. Cache state in memory or read inside `LaunchedEffect` so page transitions stay smooth.",
                    )
                }
                return
            }
            current = current.uastParent
        }
    }

    companion object {
        private val SAFE_SIDE_EFFECT_CALLS = setOf(
            "LaunchedEffect",
            "DisposableEffect",
            "SideEffect",
            "remember",
            "clickable",
            "launch",
        )

        val RAW_OVERLAY_USAGE: Issue = Issue.create(
            id = "HyperRawOverlayUsage",
            briefDescription = "Raw Miuix glass overlay or top bar bypasses HyperOS UI safety wrappers",
            explanation = "Direct calls to `GlassDialog`, `GlassBottomSheet`, and `GlassTopAppBar` bypass exit-state retention, safe sheet header clearance, and 8 dp top-bar action spacing. Use `HyperDialog`/`HyperItemDialog`, `HyperBottomSheet`/`HyperItemBottomSheet`, and `HyperTopBar` instead.",
            category = Category.CORRECTNESS,
            priority = 8,
            severity = Severity.ERROR,
            implementation = Implementation(HyperUiDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )

        val DISABLED_COLOR_OVERRIDE: Issue = Issue.create(
            id = "HyperDisabledColorOverride",
            briefDescription = "Avoid overriding disabledColor on Miuix submit buttons",
            explanation = "Submitting buttons must use the native grayed-out disabled fill with a centred 20 dp spinner (`HyperSubmitButton`), never a forced bright primary fill while disabled.",
            category = Category.USABILITY,
            priority = 7,
            severity = Severity.ERROR,
            implementation = Implementation(HyperUiDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )

        val PREFS_IN_COMPOSITION: Issue = Issue.create(
            id = "HyperPrefsInComposition",
            briefDescription = "SharedPreferences read directly during composition",
            explanation = "Reading `SharedPreferences` during composition causes frame drops during page open animations. Cache loaded values in memory or read them asynchronously.",
            category = Category.PERFORMANCE,
            priority = 7,
            severity = Severity.ERROR,
            implementation = Implementation(HyperUiDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )
    }
}
