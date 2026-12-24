// Relocated for HyperKit. See NOTICE for sources and adaptations.
package dev.hyperkit.screens.vendor.softglass

import androidx.compose.runtime.Immutable
import dev.hyperkit.screens.vendor.softglass.glass.GlassFill
import dev.hyperkit.screens.vendor.softglass.glass.GlassTone
import dev.hyperkit.screens.vendor.softglass.glass.NoneFill
import dev.hyperkit.screens.vendor.softglass.glass.SoftGlassStyle
import dev.hyperkit.screens.vendor.softglass.glass.TokenTone

/** 一份完整的玻璃渲染参数与它的基调、填充策略。 */
@Immutable
data class GlassSpec(
    val style: SoftGlassStyle,
    val tone: GlassTone = TokenTone,
    val fill: GlassFill = NoneFill,
)

/** 悬浮控件的样式：套上基调与填充，非柔光档关闭折射和方向光。 */
fun GlassSpec.chromeStyle(
    level: GlassMaterialLevel,
    isDark: Boolean,
    fill: GlassFill = this.fill,
    tone: GlassTone = this.tone,
): SoftGlassStyle {
    val resolved = style.copy(fill = fill, tone = tone).filled(isDark)
    return if (level == GlassMaterialLevel.SOFT || level == GlassMaterialLevel.LIQUID) {
        resolved
    } else {
        resolved.copy(refractionScale = 0f, edgeHighlight = false)
    }
}

object GlassPreset {
    /** 当前应用口径：与既有默认样式逐字段一致。 */
    /** 库默认档：HyperOS 大面板档位的完整参数。 */
    val Default: GlassSpec = GlassSpec(SoftGlassStyle())


    fun of(token: GlassToken): GlassSpec = token.spec
}
