package dev.hyperkit.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue

class HyperLintRegistry : IssueRegistry() {
    override val issues: List<Issue> = listOf(
        HyperUiDetector.RAW_OVERLAY_USAGE,
        HyperUiDetector.DISABLED_COLOR_OVERRIDE,
        HyperUiDetector.PREFS_IN_COMPOSITION,
        HyperManifestAndCopyDetector.MISSING_ADJUST_RESIZE,
        HyperManifestAndCopyDetector.MIDDLE_DOT_COPY,
    )

    override val api: Int = CURRENT_API

    override val minApi: Int = 14

    override val vendor: Vendor = Vendor(
        vendorName = "HyperKit",
        identifier = "dev.hyperkit:hyperos-ui-lint",
    )
}
