package dev.hyperkit.screens

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.hyperkit.motion.PreferenceExpansion
import dev.hyperkit.ui.*
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.*
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

data class HyperAppearanceLabels(
    val mode: String = "Theme mode",
    val modeName: (HyperMode) -> String = { if (it == HyperMode.System) "Follow system" else it.name },
    val monet: String = "Monet colors",
    val accent: String = "Accent color",
    val accentName: (HyperAccent) -> String = { it.name },
    val style: String = "Color style",
    val styleName: (ThemePaletteStyle) -> String = { it.name.replace("TonalSpot", "Tonal Spot").replace("FruitSalad", "Fruit Salad") },
    val black: String = "Pure black background",
    val blur: String = "Blur effects",
    val scale: String = "Interface scale",
    val range: String = "Enter a percentage from 80 to 110",
    val cancel: String = "Cancel",
    val confirm: String = "Apply",
)

@Composable
fun HyperAppearanceScreen(
    value: HyperAppearance,
    onChange: (HyperAppearance) -> Unit,
    modifier: Modifier = Modifier,
    labels: HyperAppearanceLabels = HyperAppearanceLabels(),
    blurSupported: Boolean = Build.VERSION.SDK_INT >= 31,
    padding: PaddingValues = PaddingValues(16.dp),
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: ScrollBehavior? = null,
    backdrop: LayerBackdrop? = null,
) {
    var editScale by remember { mutableStateOf(false) }
    val overlayBackdrop = LocalHyperOverlayBackdrop.current ?: backdrop ?: LocalHyperBackdrop.current
    LazyColumn(
        state = listState,
        overscrollEffect = null,
        modifier = modifier
            .fillMaxSize()
            .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
            .scrollEndHaptic()
            .overScrollVertical(onOffsetChanged = { offset ->
                scrollBehavior?.state?.overscrollOffset = offset
            })
            .then(if (scrollBehavior != null) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else Modifier),
        contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("palette") {
            GlassCard {
                GlassDropdownPreference(
                    { onChange(value.copy(mode = HyperMode.entries[it])) },
                    HyperMode.entries.map(labels.modeName), value.mode.ordinal, labels.mode, overlayBackdrop,
                )
                SwitchPreference(value.monet, { onChange(value.copy(monet = it)) }, labels.monet)
                PreferenceExpansion(value.monet) {
                    GlassDropdownPreference(
                        { onChange(value.copy(accent = HyperAccent.entries[it])) },
                        HyperAccent.entries.map(labels.accentName), value.accent.ordinal, labels.accent, overlayBackdrop,
                    )
                    // Android supplies the entire palette for the system seed.
                    PreferenceExpansion(value.accent.seed != null) {
                        GlassDropdownPreference(
                            { onChange(value.copy(palette = ThemePaletteStyle.entries[it])) },
                            ThemePaletteStyle.entries.map(labels.styleName), value.palette.ordinal, labels.style, overlayBackdrop,
                        )
                    }
                    SwitchPreference(value.pureBlack, { onChange(value.copy(pureBlack = it)) }, labels.black)
                }
            }
        }
        item("effects") {
            GlassCard {
                SwitchPreference(value.blur && blurSupported, { onChange(value.copy(blur = it)) }, labels.blur, enabled = blurSupported)
                var preview by remember(value.scale) { mutableFloatStateOf(value.scale.toFloat()) }
                ArrowPreference(
                    title = labels.scale, summary = "${preview.roundToInt()}%", onClick = { editScale = true },
                )
                Slider(
                    value = preview, onValueChange = { preview = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                    valueRange = 80f..110f, steps = 29,
                    showKeyPoints = true, keyPoints = listOf(80f, 90f, 100f, 110f),
                    magnetThreshold = 0.01f, hapticEffect = SliderDefaults.SliderHapticEffect.Step,
                    onValueChangeFinished = { onChange(value.copy(scale = preview.roundToInt().coerceIn(80, 110))) },
                )
            }
        }
    }
    HyperTextInputDialog(
        show = editScale, title = labels.scale, initialValue = value.scale.toString(),
        cancelText = labels.cancel, confirmText = labels.confirm, summary = labels.range,
        onDismiss = { editScale = false },
        onConfirm = { editScale = false; onChange(value.copy(scale = it.toInt())) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        maxLength = 3, inputFilter = { text -> text.filter { it in '0'..'9' } },
        validate = { if ((it.toIntOrNull() ?: 0) in 80..110) null else labels.range },
    )
}
