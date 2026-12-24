// Relocated for HyperKit. See NOTICE for sources and adaptations.
// HyperLPA Android source adaptation, 2026-12-16. See NOTICE.
package dev.hyperkit.screens.vendor.softglass.internal

import android.graphics.BlurMaskFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.nativePaint

internal fun Paint.blur(radius: Float) {
    nativePaint.maskFilter =
        if (radius > 0f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) else null
}
