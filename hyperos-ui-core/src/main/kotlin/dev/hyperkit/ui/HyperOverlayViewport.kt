package dev.hyperkit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import dev.hyperkit.motion.LocalHyperBlurEnabled
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Use inside the content slot of the outermost Miuix Scaffold. This records the finished
 * page, including bars. Only overlays rendered by the root popup host can sample it.
 * A top bar or a button inside this layer must sample its own sibling instead.
 */
val LocalHyperOverlayBackdrop = compositionLocalOf<LayerBackdrop?> { null }

@Composable
fun HyperOverlayViewport(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val layer = if (LocalHyperBlurEnabled.current) {
        rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    } else null
    CompositionLocalProvider(LocalHyperOverlayBackdrop provides layer) {
        Box(modifier.fillMaxSize().then(if (layer == null) Modifier else Modifier.layerBackdrop(layer)), content = content)
    }
}
