// Relocated for HyperKit. See NOTICE for sources and adaptations.
// HyperLPA Android source adaptation, 2026-12-16. See NOTICE.
package dev.hyperkit.screens.vendor.softglass.platform

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast

@ChecksSdkIntAtLeast(Build.VERSION_CODES.S)
fun isRenderEffectSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@ChecksSdkIntAtLeast(Build.VERSION_CODES.TIRAMISU)
fun isRuntimeShaderSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

fun isRuntimeShaderEffectSupported(): Boolean = isRuntimeShaderSupported()

fun isSoftGlassShaderAvailable(): Boolean = Build.VERSION.SDK_INT >= 33
