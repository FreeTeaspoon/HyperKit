package dev.hyperkit.lint

import com.android.SdkConstants.ANDROID_URI
import com.android.SdkConstants.TAG_ACTIVITY
import com.android.resources.ResourceFolderType
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.ResourceXmlDetector
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.XmlContext
import org.w3c.dom.Element

class HyperManifestAndCopyDetector : ResourceXmlDetector() {

    override fun appliesTo(folderType: ResourceFolderType): Boolean =
        folderType == ResourceFolderType.VALUES

    override fun getApplicableElements(): Collection<String> =
        listOf(TAG_ACTIVITY, "string")

    override fun visitElement(context: XmlContext, element: Element) {
        when (element.tagName) {
            TAG_ACTIVITY -> checkActivitySoftInput(context, element)
            "string" -> checkMiddleDotCopy(context, element)
        }
    }

    private fun checkActivitySoftInput(context: XmlContext, element: Element) {
        if (context.file.name != "AndroidManifest.xml") return
        val theme = element.getAttributeNS(ANDROID_URI, "theme").orEmpty()
        if (theme.contains("NoDisplay", ignoreCase = true) || theme.contains("Translucent", ignoreCase = true)) {
            return
        }
        val mode = element.getAttributeNS(ANDROID_URI, "windowSoftInputMode").orEmpty()
        if (!mode.contains("adjustResize")) {
            context.report(
                MISSING_ADJUST_RESIZE,
                element,
                context.getNameLocation(element),
                "Activities hosting Miuix `OverlayDialog` / `GlassDialog` must declare `android:windowSoftInputMode=\"adjustResize\"`.",
            )
        }
    }

    private fun checkMiddleDotCopy(context: XmlContext, element: Element) {
        val text = element.textContent.orEmpty()
        if ('\u00B7' in text) {
            context.report(
                MIDDLE_DOT_COPY,
                element,
                context.getLocation(element),
                "Avoid middle dot (`\u00B7`) separators in UI copy; use commas or plain spacing instead.",
            )
        }
    }

    companion object {
        val MISSING_ADJUST_RESIZE: Issue = Issue.create(
            id = "HyperMissingAdjustResize",
            briefDescription = "Activity missing android:windowSoftInputMode=\"adjustResize\"",
            explanation = "Edge-to-edge activities hosting Miuix `OverlayDialog` or `GlassDialog` require `android:windowSoftInputMode=\"adjustResize\"` so keyboard-enabled dialogs position cleanly above the IME.",
            category = Category.CORRECTNESS,
            priority = 9,
            severity = Severity.ERROR,
            implementation = Implementation(
                HyperManifestAndCopyDetector::class.java,
                Scope.MANIFEST_SCOPE,
            ),
        )

        val MIDDLE_DOT_COPY: Issue = Issue.create(
            id = "HyperMiddleDotCopy",
            briefDescription = "Middle dot separator found in UI string resource",
            explanation = "Prefer commas or plain spacing over middle dots (`\u00B7`) in user-facing labels and summaries.",
            category = Category.TYPOGRAPHY,
            priority = 5,
            severity = Severity.ERROR,
            implementation = Implementation(
                HyperManifestAndCopyDetector::class.java,
                Scope.RESOURCE_FILE_SCOPE,
            ),
        )
    }
}
