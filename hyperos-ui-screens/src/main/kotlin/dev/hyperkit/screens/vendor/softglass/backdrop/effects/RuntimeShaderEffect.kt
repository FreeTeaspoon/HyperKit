// Relocated for HyperKit. See NOTICE for sources and adaptations.
package dev.hyperkit.screens.vendor.softglass.backdrop.effects

import dev.hyperkit.screens.vendor.softglass.backdrop.GlassEffectScope
import dev.hyperkit.screens.vendor.softglass.internal.LiveShaderBuildScope
import dev.hyperkit.screens.vendor.softglass.internal.glassChain
import dev.hyperkit.screens.vendor.softglass.internal.glassRuntimeShaderEffect
import dev.hyperkit.screens.vendor.softglass.platform.GlassRuntimeShader
import dev.hyperkit.screens.vendor.softglass.platform.isRuntimeShaderEffectSupported

fun GlassEffectScope.runtimeShaderEffect(
    key: String,
    shaderString: String,
    uniformShaderName: String,
    block: GlassRuntimeShader.() -> Unit,
) {
    if (!isRuntimeShaderEffectSupported()) return
    // 建 shader 时记下当前外扩量，applySoftGlass 自己折算采样层尺寸，调用点不用传
    val shader = LiveShaderBuildScope.with(padding) {
        obtainShader(key, shaderString).apply(block)
    }
    renderEffect = renderEffect.glassChain(glassRuntimeShaderEffect(shader, uniformShaderName))
}
