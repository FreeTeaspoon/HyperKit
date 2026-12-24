package dev.hyperkit.screens

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import dev.hyperkit.motion.LocalHyperBlurEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.*

enum class HyperMode { System, Light, Dark }

enum class HyperAccent(val seed: Color?) {
    System(null), Blue(Color(0xFF3482FA)), Purple(Color(0xFF8B5CF6)), Pink(Color(0xFFE64F93)),
    Red(Color(0xFFD83D46)), Orange(Color(0xFFF57925)), Yellow(Color(0xFFFFBF00)),
    Green(Color(0xFF219653)), Teal(Color(0xFF00897B)),
}

data class HyperAppearance(
    val mode: HyperMode = HyperMode.System,
    val monet: Boolean = false,
    val accent: HyperAccent = HyperAccent.System,
    val palette: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
    val pureBlack: Boolean = false,
    val blur: Boolean = true,
    val scale: Int = 100,
) {
    init { require(scale in 80..110) }

    internal fun encode() = listOf(mode.name, monet, accent.name, palette.name, pureBlack, blur, scale).joinToString("|")

    companion object {
        internal fun decode(value: String?): HyperAppearance {
            val fields = value?.split('|') ?: return HyperAppearance()
            return runCatching {
                HyperAppearance(
                    HyperMode.valueOf(fields[0]), fields[1].toBooleanStrict(),
                    HyperAccent.valueOf(fields[2]), ThemePaletteStyle.valueOf(fields[3]),
                    fields[4].toBooleanStrict(), fields[5].toBooleanStrict(), fields[6].toInt().coerceIn(80, 110),
                )
            }.getOrDefault(HyperAppearance())
        }
    }
}

/** Optional store for new apps. Existing apps can keep their own storage and pass state directly. */
class HyperAppearanceStore(context: Context, private val name: String = "dev.hyperkit.appearance") {
    private val app = context.applicationContext
    private val prefs by lazy { app.getSharedPreferences(name, Context.MODE_PRIVATE) }

    suspend fun read(): HyperAppearance = withContext(Dispatchers.IO) {
        HyperAppearance.decode(prefs.getString("appearance.v1", null))
    }

    /** Call after [read]. SharedPreferences updates memory synchronously and persists in write order. */
    fun write(value: HyperAppearance) = prefs.edit().putString("appearance.v1", value.encode()).apply()
}

@Composable
fun HyperTheme(
    appearance: HyperAppearance,
    blurSupported: Boolean = Build.VERSION.SDK_INT >= 31,
    content: @Composable () -> Unit,
) {
    val mode = when (appearance.mode) {
        HyperMode.System -> if (appearance.monet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
        HyperMode.Light -> if (appearance.monet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
        HyperMode.Dark -> if (appearance.monet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
    }
    val dark = appearance.mode == HyperMode.Dark || (appearance.mode == HyperMode.System && isSystemInDarkTheme())
    val controller = remember(mode, appearance.accent, appearance.palette) {
        ThemeController(mode, keyColor = appearance.accent.seed, paletteStyle = appearance.palette)
    }
    val effective = if (dark && appearance.monet && appearance.pureBlack) {
        val palette = controller.currentColors()
        remember(palette) {
            ThemeController(ColorSchemeMode.Dark, darkColors = palette.copy(surface = Color.Black))
        }
    } else controller
    val base = LocalDensity.current
    val scaled = remember(base, appearance.scale) { Density(base.density * appearance.scale / 100f, base.fontScale) }
    CompositionLocalProvider(
        LocalDensity provides scaled,
        LocalHyperBlurEnabled provides (appearance.blur && blurSupported),
    ) {
        MiuixTheme(controller = effective, content = content)
    }
}
