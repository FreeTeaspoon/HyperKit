// Relocated for HyperKit. See NOTICE for sources and adaptations.
// HyperLPA Android source adaptation, 2026-12-16. See NOTICE.
package dev.hyperkit.screens.vendor.nexioui.textbutton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hyperkit.screens.vendor.nexioui.internal.GlassDragStretchRatio
import dev.hyperkit.screens.vendor.nexioui.internal.GlassDragTranslationDamping
import dev.hyperkit.screens.vendor.nexioui.internal.computeDragTransform
import dev.hyperkit.screens.vendor.nexioui.interaction.InteractiveHighlight
import dev.hyperkit.screens.vendor.nexioui.material.NexioMaterial
import top.yukonga.miuix.kmp.basic.Text
import dev.hyperkit.screens.vendor.nexioui.theme.NexioTheme
import dev.hyperkit.screens.vendor.softglass.backdrop.GlassBackdrop
import dev.hyperkit.screens.vendor.softglass.backdrop.GlassEffectScope
import dev.hyperkit.screens.vendor.softglass.backdrop.drawBackdrop
import dev.hyperkit.screens.vendor.softglass.backdrop.effects.blur
import dev.hyperkit.screens.vendor.softglass.backdrop.effects.runtimeShaderEffect
import dev.hyperkit.screens.vendor.softglass.glass.BrightTone
import dev.hyperkit.screens.vendor.softglass.glass.CustomizeFill
import dev.hyperkit.screens.vendor.softglass.glass.SOFT_GLASS_LIVE_SHADER
import dev.hyperkit.screens.vendor.softglass.glass.ThemeFill
import dev.hyperkit.screens.vendor.softglass.glass.applySoftGlass
import dev.hyperkit.screens.vendor.softglass.shape.ContinuousCapsule

private const val LIVE_TEXT_BUTTON_GLASS_KEY = "NexioSoftGlassLiveTextButton"

/**
 * 悬浮液态玻璃文字按钮：依赖调用方的 [backdrop] 采样，自带投影、按压高光、拖动形变，不裁切形变。
 *
 * @param text 按钮文案。
 * @param onClick 点击回调。
 * @param backdrop 底层玻璃采样。
 * @param modifier 外层修饰符。
 * @param enabled 是否可点击。
 * @param minHeight 最小高度。
 * @param primary 主按钮使用主题色，次按钮使用中性底色。
 * @param fillColor 显式指定玻璃着色；非空时覆盖 primary / 中性色的填充。
 * @param textColor 显式指定文案颜色；非空时覆盖按 primary 推导的文字色。
 */
@Composable
fun TextButton(
    text: String,
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = TextButtonDefaults.MinHeight,
    primary: Boolean = true,
    fillColor: Color? = null,
    textColor: Color? = null,
    actionModifier: Modifier = Modifier,
    primaryTintStrength: Float = 1f,
    material: NexioMaterial,
) {
    val animationScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val colorScheme = NexioTheme.colorScheme
    val isLightTheme = !NexioTheme.isDark
    // The drag observer is independent of clickable and also sees disabled touches.
    val currentEnabled = rememberUpdatedState(enabled)
    val interactiveHighlight = remember(animationScope, isLightTheme) {
        InteractiveHighlight(
            animationScope = animationScope,
            isDark = { !isLightTheme },
            pressFrozen = { !currentEnabled.value },
        )
    }
    val interactionSource = remember { MutableInteractionSource() }

    // Mix only the tint towards the theme surface. Fading the rendered layer would
    // composite sharp, unfiltered list text back over the frosted sample.
    val strength = primaryTintStrength.coerceIn(0f, 1f)
    val primaryTint = if (strength == 1f) colorScheme.primary else {
        colorScheme.primary.copy(alpha = strength).compositeOver(colorScheme.surface)
    }
    val resolvedContainerColor = if (fillColor != null) {
        // 显式着色由调用方决定透明度（淡色按钮直接传带 alpha 的颜色）
        fillColor
    } else if (primary) {
        if (isLightTheme) {
            primaryTint.copy(alpha = material.solidSurfaceAlpha(0.72f))
        } else {
            primaryTint.copy(alpha = material.solidSurfaceAlpha(0.62f))
        }
    } else if (isLightTheme) {
        Color.White.copy(alpha = material.solidSurfaceAlpha(0.76f))
    } else {
        colorScheme.surfaceContainer.copy(alpha = material.solidSurfaceAlpha(0.84f))
    }
    val resolvedTextColor = textColor ?: if (primary) {
        Color.White
    } else if (isLightTheme) {
        Color.Black.copy(alpha = 0.85f)
    } else {
        Color.White.copy(alpha = 0.85f)
    }
    // HyperKit draws outside the capsule only. A dark neutral shadow must stay dark
    // on dark surfaces and must not be composited through a translucent button.
    val shadowColor = if (primary && fillColor == null) colorScheme.primary else Color.Black
    val shadowAlpha = when {
        fillColor != null -> 0.06f
        primary -> 0.18f * strength
        isLightTheme -> 0.10f
        else -> 0.18f
    }

    val buttonShape: Shape = remember { ContinuousCapsule() }
    val buttonShapeBlock: () -> Shape = remember { { buttonShape } }
    val glassBlur = material.glassBlurDp()
    val glassEffectsOn = material.glassEffectsEnabled()
    val buttonGlassStyle = material.chromeGlassStyle(
        isDark = !isLightTheme,
        fill = when {
            fillColor != null -> CustomizeFill(fillColor)
            primary -> CustomizeFill(primaryTint)
            else -> ThemeFill
        },
        tone = BrightTone,
    )
    // drawBackdrop 按引用比较 shape / effects / onDrawSurface，lambda 每帧新建会重录采样层。
    val buttonEffects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, buttonGlassStyle) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
                runtimeShaderEffect(
                    key = LIVE_TEXT_BUTTON_GLASS_KEY,
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = buttonGlassStyle,
                        width = size.width,
                        height = size.height,
                    )
                }
            }
        }
    }
    val buttonOnDrawSurface: DrawScope.() -> Unit = remember(resolvedContainerColor, interactiveHighlight) {
        {
            drawRect(resolvedContainerColor)
            drawRect(Color.Black.copy(alpha = 0.03f * interactiveHighlight.pressProgress))
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                clip = false
                val drag = computeDragTransform(
                    width = size.width,
                    height = size.height,
                    fraction = 1f,
                    pressProgress = interactiveHighlight.pressProgress,
                    offset = interactiveHighlight.offset,
                    density = this,
                    shapeAspectRatio = 1f,
                    stretchRatio = GlassDragStretchRatio,
                    translationDamping = GlassDragTranslationDamping,
                )
                // Transform the completed glass layer. Scaling the sample itself exposes
                // the edge of the backdrop at the ends of a wide, stretched capsule.
                val room = 24.dp.toPx()
                scaleX = drag.scaleX.coerceAtMost(1f + room / size.width.coerceAtLeast(1f))
                scaleY = drag.scaleY.coerceAtMost(1.24f)
                val horizontal = (room - size.width * (scaleX - 1f) / 2f).coerceAtLeast(0f)
                translationX = drag.translationX.coerceIn(-horizontal, horizontal)
                translationY = drag.translationY.coerceIn(-12.dp.toPx(), 12.dp.toPx())
            },
        contentAlignment = Alignment.Center,
    ) {
        // Native Paint.maskFilter is ignored by hardware canvases. Draw the shadow
        // independently so the unblurred path cannot show through live glass.
        Spacer(Modifier.matchParentSize().drawWithCache {
            val radius = CornerRadius(size.height / 2f)
            val outline = Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), radius)) }
            onDrawWithContent {
                clipPath(outline, ClipOp.Difference) { this@onDrawWithContent.drawContent() }
            }
        }.dropShadow(buttonShape, Shadow(
            radius = 10.dp, color = shadowColor.copy(alpha = shadowAlpha), offset = DpOffset(0.dp, 4.dp),
        )))
        Box(
            modifier = actionModifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    enabled = enabled,
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        onClick()
                    },
                )
                .drawBackdrop(
                    backdrop = backdrop,
                    shadow = null,
                    shape = buttonShapeBlock,
                    effects = buttonEffects,
                    // 柔光自己画玻璃色与方向光；无材质档不跑 shader，必须留容器色。
                    onDrawSurface = if (glassEffectsOn) null else buttonOnDrawSurface,
                )
                .then(interactiveHighlight.modifier)
                .then(interactiveHighlight.gestureModifier)
                .defaultMinSize(minHeight = minHeight)
                .padding(horizontal = TextButtonDefaults.HorizontalPadding, vertical = TextButtonDefaults.VerticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = NexioTheme.textStyles.button,
                fontWeight = FontWeight.Medium,
                color = resolvedTextColor,
                // 父级对齐在测量期不可见，必须显式居中，避免文案变长时先贴左再滑回。
                textAlign = TextAlign.Center,
            )
        }
    }
}
