// Adapted from compose-miuix-ui example (OS3BgFrag / BgEffectPainter), Apache-2.0.
package dev.hyperkit.screens

import android.provider.Settings
import android.view.Choreographer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import top.yukonga.miuix.kmp.material.LocalRuntimeShaderCache
import top.yukonga.miuix.kmp.material.RuntimeShaderCache
import top.yukonga.miuix.kmp.material.asBrush
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HyperAboutBackground(
    dynamicBackground: Boolean,
    modifier: Modifier = Modifier,
    backdropModifier: Modifier = Modifier,
    alpha: () -> Float = { 1f },
    content: @Composable BoxScope.() -> Unit,
) {
    if (!isRuntimeShaderSupported() || !isRenderEffectSupported()) {
        Box(modifier = modifier, content = content)
        return
    }
    Box(modifier = modifier) {
        val context = LocalContext.current
        val animationsEnabled = remember(context) {
            runCatching {
                Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
            }.getOrDefault(true)
        }
        val currentAlpha by rememberUpdatedState(alpha)
        val visible by remember { derivedStateOf { currentAlpha() > 0f } }
        val playing = dynamicBackground && animationsEnabled && visible
        val surface = MiuixTheme.colorScheme.surface
        val isDark = surface.luminance() < 0.5f
        val shaderCache = LocalRuntimeShaderCache.current
        val painter = remember(shaderCache) { AboutShaderPainter(shaderCache) }
        val preset = remember(isDark) { AboutShaderConfig.get(isDark) }

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .then(
                    AboutShaderElement(
                        painter = painter,
                        preset = preset,
                        isDark = isDark,
                        surface = surface,
                        playing = playing,
                        alpha = alpha,
                    ),
                ),
        )
        content()
    }
}

private object AboutShaderConfig {
    class Config(
        val points: FloatArray,
        val colors1: FloatArray,
        val colors2: FloatArray,
        val colors3: FloatArray,
        val colorInterpPeriod: Float,
        val lightOffset: Float,
        val saturateOffset: Float,
        val pointOffset: Float,
    )

    private val Light = Config(
        points = floatArrayOf(0.8f, 0.2f, 1f, 0.8f, 0.9f, 1f, 0.2f, 0.9f, 1f, 0.2f, 0.2f, 1f),
        colors1 = floatArrayOf(1f, 0.9f, 0.94f, 1f, 1f, 0.84f, 0.89f, 1f, 0.97f, 0.73f, 0.82f, 1f, 0.64f, 0.65f, 0.98f, 1f),
        colors2 = floatArrayOf(0.58f, 0.74f, 1f, 1f, 1f, 0.9f, 0.93f, 1f, 0.74f, 0.76f, 1f, 1f, 0.97f, 0.77f, 0.84f, 1f),
        colors3 = floatArrayOf(0.98f, 0.86f, 0.9f, 1f, 0.6f, 0.73f, 0.98f, 1f, 0.92f, 0.93f, 1f, 1f, 0.56f, 0.69f, 1f, 1f),
        colorInterpPeriod = 5f,
        lightOffset = 0.1f,
        saturateOffset = 0.2f,
        pointOffset = 0.2f,
    )

    private val Dark = Config(
        points = floatArrayOf(0.8f, 0.2f, 1f, 0.8f, 0.9f, 1f, 0.2f, 0.9f, 1f, 0.2f, 0.2f, 1f),
        colors1 = floatArrayOf(0.2f, 0.06f, 0.88f, 0.4f, 0.3f, 0.14f, 0.55f, 0.5f, 0f, 0.64f, 0.96f, 0.5f, 0.11f, 0.16f, 0.83f, 0.4f),
        colors2 = floatArrayOf(0.07f, 0.15f, 0.79f, 0.5f, 0.62f, 0.21f, 0.67f, 0.5f, 0.06f, 0.25f, 0.84f, 0.5f, 0f, 0.2f, 0.78f, 0.5f),
        colors3 = floatArrayOf(0.58f, 0.3f, 0.74f, 0.4f, 0.27f, 0.18f, 0.6f, 0.5f, 0.66f, 0.26f, 0.62f, 0.5f, 0.12f, 0.16f, 0.7f, 0.6f),
        colorInterpPeriod = 8f,
        lightOffset = 0f,
        saturateOffset = 0.17f,
        pointOffset = 0.4f,
    )

    fun get(isDark: Boolean): Config = if (isDark) Dark else Light
}

private class AboutShaderPainter(private val shaderCache: RuntimeShaderCache) {
    val runtimeShader by lazy {
        shaderCache.obtainRuntimeShader("HyperKitAboutBackground", AboutShaderSource).also {
            it.setFloatUniform("uTranslateY", 0f)
            it.setFloatUniform("uNoiseScale", 1.5f)
            it.setFloatUniform("uPointRadiusMulti", 1f)
            it.setFloatUniform("uAlphaMulti", 1f)
        }
    }
    val brush: Brush by lazy { runtimeShader.asBrush() }

    private val resolution = FloatArray(2)
    private val bound = FloatArray(4)
    private val colors = FloatArray(16)
    private val animatedPoints = FloatArray(8)
    private var animationTime = Float.NaN
    private var darkMode: Boolean? = null
    private var logoHeight = Float.NaN
    private var totalHeight = Float.NaN
    private var totalWidth = Float.NaN
    private var colorStage = Float.NaN
    private var colorPreset: AboutShaderConfig.Config? = null
    private var pointsTime = Float.NaN
    private var pointsPreset: AboutShaderConfig.Config? = null

    fun updateResolution(width: Float, height: Float) {
        if (resolution[0] == width && resolution[1] == height) return
        resolution[0] = width
        resolution[1] = height
        runtimeShader.setFloatUniform("uResolution", resolution)
    }

    fun updateAnimationTime(time: Float) {
        if (animationTime == time) return
        animationTime = time
        runtimeShader.setFloatUniform("uAnimTime", time)
    }

    fun updateAnimatedPoints(time: Float, preset: AboutShaderConfig.Config) {
        if (pointsTime == time && pointsPreset === preset) return
        for (index in 0 until 4) {
            val sourceX = preset.points[index * 3]
            val sourceY = preset.points[index * 3 + 1]
            val animatedX = sourceX + sin(time + sourceY) * preset.pointOffset
            val animatedY = sourceY + cos(time + animatedX) * preset.pointOffset
            animatedPoints[index * 2] = animatedX
            animatedPoints[index * 2 + 1] = animatedY
        }
        runtimeShader.setFloatUniform("uPointsAnim", animatedPoints)
        pointsTime = time
        pointsPreset = preset
    }

    fun updateColors(preset: AboutShaderConfig.Config, stage: Float) {
        if (colorPreset === preset && colorStage == stage) return
        val base = stage.toInt()
        val fraction = stage - base
        val start = colorsFor(preset, base)
        val end = colorsFor(preset, base + 1)
        for (index in colors.indices) {
            colors[index] = start[index] + (end[index] - start[index]) * fraction
        }
        runtimeShader.setFloatUniform("uColors", colors)
        colorPreset = preset
        colorStage = stage
    }

    private fun colorsFor(preset: AboutShaderConfig.Config, index: Int): FloatArray = when (index.mod(4)) {
        1 -> preset.colors1
        3 -> preset.colors3
        else -> preset.colors2
    }

    fun updateBounds(drawHeight: Float, height: Float, width: Float) {
        if (logoHeight == drawHeight && totalHeight == height && totalWidth == width) return
        val heightRatio = drawHeight / height
        if (width <= height) {
            bound[0] = 0f
            bound[1] = 1f - heightRatio
            bound[2] = 1f
            bound[3] = heightRatio
        } else {
            val aspectRatio = width / height
            val contentCenterY = 1f - heightRatio / 2f
            bound[0] = 0f
            bound[1] = contentCenterY - aspectRatio / 2f
            bound[2] = 1f
            bound[3] = aspectRatio
        }
        runtimeShader.setFloatUniform("uBound", bound)
        logoHeight = drawHeight
        totalHeight = height
        totalWidth = width
    }

    fun updatePreset(isDark: Boolean, preset: AboutShaderConfig.Config) {
        if (darkMode == isDark) return
        runtimeShader.setFloatUniform("uPoints", preset.points)
        runtimeShader.setFloatUniform("uLightOffset", preset.lightOffset)
        runtimeShader.setFloatUniform("uSaturateOffset", preset.saturateOffset)
        darkMode = isDark
    }
}

private data class AboutShaderElement(
    val painter: AboutShaderPainter,
    val preset: AboutShaderConfig.Config,
    val isDark: Boolean,
    val surface: Color,
    val playing: Boolean,
    val alpha: () -> Float,
) : ModifierNodeElement<AboutShaderNode>() {
    override fun create() = AboutShaderNode(painter, preset, isDark, surface, playing, alpha)

    override fun update(node: AboutShaderNode) {
        node.update(painter, preset, isDark, surface, playing, alpha)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "hyperAboutBackground"
        properties["isDark"] = isDark
        properties["playing"] = playing
    }
}

private class AboutShaderNode(
    private var painter: AboutShaderPainter,
    private var preset: AboutShaderConfig.Config,
    private var isDark: Boolean,
    private var surface: Color,
    private var playing: Boolean,
    private var alpha: () -> Float,
) : Modifier.Node(), DrawModifierNode {
    private val choreographer = Choreographer.getInstance()
    private var animationTime = 0f
    private var startOffset = 0f
    private var originNanos = 0L
    private var lastFrameNanos = 0L
    private var scheduled = false
    private var offscreenLayer: GraphicsLayer? = null
    private var lastLayerWidth = 0
    private var lastLayerHeight = 0
    private var lastDarkMode: Boolean? = null
    private var lastPreset: AboutShaderConfig.Config? = null
    private var lastStage = Float.NaN
    private var lastAnimTime = Float.NaN

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            scheduled = false
            if (!isAttached || !playing) return
            if (originNanos == 0L) {
                originNanos = frameTimeNanos
                lastFrameNanos = frameTimeNanos
            } else if (frameTimeNanos - lastFrameNanos >= MinimumFrameNanos) {
                lastFrameNanos = frameTimeNanos
                animationTime = startOffset + (frameTimeNanos - originNanos) / 1_000_000_000f
                invalidateDraw()
            }
            scheduleNextFrame()
        }
    }

    override fun onAttach() {
        if (playing) startAnimation()
    }

    override fun onDetach() {
        stopAnimation()
        offscreenLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        offscreenLayer = null
        lastLayerWidth = 0
        lastLayerHeight = 0
        lastDarkMode = null
        lastPreset = null
        lastStage = Float.NaN
        lastAnimTime = Float.NaN
    }

    fun update(
        painter: AboutShaderPainter,
        preset: AboutShaderConfig.Config,
        isDark: Boolean,
        surface: Color,
        playing: Boolean,
        alpha: () -> Float,
    ) {
        this.painter = painter
        this.preset = preset
        this.isDark = isDark
        this.surface = surface
        this.alpha = alpha
        if (this.playing != playing) {
            this.playing = playing
            if (playing && isAttached) startAnimation() else stopAnimation()
        }
        invalidateDraw()
    }

    private fun startAnimation() {
        startOffset = animationTime
        originNanos = 0L
        lastFrameNanos = 0L
        scheduleNextFrame()
    }

    private fun stopAnimation() {
        if (scheduled) {
            choreographer.removeFrameCallback(frameCallback)
            scheduled = false
        }
    }

    private fun scheduleNextFrame() {
        if (!scheduled && isAttached && playing) {
            scheduled = true
            choreographer.postFrameCallback(frameCallback)
        }
    }

    private fun computeColorStage(): Float {
        val period = preset.colorInterpPeriod.coerceAtLeast(1f)
        val raw = animationTime / period
        val base = floor(raw)
        val t = (raw - base).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        return base + eased
    }

    override fun ContentDrawScope.draw() {
        drawRect(surface)
        val currentAlpha = alpha()
        if (currentAlpha > 0f && size.width > 0f && size.height > 0f) {
            val layerWidth = ceil(size.width / ShaderDownscaleFactor).toInt().coerceAtLeast(1)
            val layerHeight = ceil(size.height / ShaderDownscaleFactor).toInt().coerceAtLeast(1)
            val stage = computeColorStage()
            val layer = offscreenLayer ?: requireGraphicsContext().createGraphicsLayer().also {
                offscreenLayer = it
            }
            val needsRecord = lastLayerWidth != layerWidth ||
                lastLayerHeight != layerHeight ||
                lastDarkMode != isDark ||
                lastPreset !== preset ||
                lastStage != stage ||
                lastAnimTime != animationTime
            if (needsRecord) {
                val targetWidth = layerWidth.toFloat()
                val targetHeight = layerHeight.toFloat()
                val drawHeight = targetHeight * 0.8f
                painter.updateResolution(targetWidth, targetHeight)
                painter.updateBounds(drawHeight, targetHeight, targetWidth)
                painter.updatePreset(isDark, preset)
                painter.updateColors(preset, stage)
                painter.updateAnimationTime(animationTime)
                painter.updateAnimatedPoints(animationTime, preset)
                layer.record(IntSize(layerWidth, layerHeight)) {
                    drawRect(painter.brush)
                }
                lastLayerWidth = layerWidth
                lastLayerHeight = layerHeight
                lastDarkMode = isDark
                lastPreset = preset
                lastStage = stage
                lastAnimTime = animationTime
            }
            layer.alpha = currentAlpha
            scale(
                scaleX = size.width / layerWidth.toFloat(),
                scaleY = size.height / layerHeight.toFloat(),
                pivot = Offset.Zero,
            ) {
                drawLayer(layer)
            }
        }
        drawContent()
    }

    private companion object {
        const val ShaderDownscaleFactor = 2f
        const val MinimumFrameNanos = 14_000_000L
    }
}

private const val AboutShaderSource = """
    uniform vec2 uResolution;
    uniform float uAnimTime;
    uniform vec4 uBound;
    uniform float uTranslateY;
    uniform vec3 uPoints[4];
    uniform vec2 uPointsAnim[4];
    uniform vec4 uColors[4];
    uniform float uAlphaMulti;
    uniform float uNoiseScale;
    uniform float uPointRadiusMulti;
    uniform float uSaturateOffset;
    uniform float uLightOffset;

    vec3 rgb2hsv(vec3 c) {
        vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
        vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
        vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
        float d = q.x - min(q.w, q.y);
        float e = 1.0e-10;
        return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
    }

    vec3 hsv2rgb(vec3 c) {
        vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
        vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
        return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
    }

    float hash(vec2 p) {
        vec3 p3 = fract(vec3(p.xyx) * 0.13);
        p3 += dot(p3, p3.yzx + 3.333);
        return fract((p3.x + p3.y) * p3.z);
    }

    float perlin(vec2 x) {
        vec2 i = floor(x); vec2 f = fract(x);
        float a = hash(i); float b = hash(i + vec2(1.0, 0.0));
        float c = hash(i + vec2(0.0, 1.0)); float d = hash(i + vec2(1.0, 1.0));
        vec2 u = f * f * (3.0 - 2.0 * f);
        return mix(a, b, u.x) + (c - a) * u.y * (1.0 - u.x) + (d - b) * u.x * u.y;
    }

    float gradientNoise(in vec2 uv) {
        return fract(52.9829189 * fract(dot(uv, vec2(0.06711056, 0.00583715))));
    }

    vec4 main(vec2 fragCoord) {
        vec2 vUv = fragCoord / uResolution;
        vUv.y = 1.0 - vUv.y;
        vec2 uv = vUv;
        uv -= vec2(0.0, uTranslateY);
        uv.xy -= uBound.xy;
        uv.xy /= uBound.zw;
        vec4 color = vec4(0.0);
        float noiseValue = perlin(vUv * uNoiseScale + vec2(-uAnimTime, -uAnimTime));
        for (int i = 0; i < 4; i++) {
            vec4 pointColor = uColors[i];
            pointColor.rgb *= pointColor.a;
            vec2 point = uPointsAnim[i];
            float rad = uPoints[i].z * uPointRadiusMulti;
            float d = distance(uv, point);
            float pct = smoothstep(rad, 0.0, d);
            color.rgb = mix(color.rgb, pointColor.rgb, pct);
            color.a = mix(color.a, pointColor.a, pct);
        }
        float oppositeNoise = smoothstep(0.0, 1.0, noiseValue);
        color.rgb /= color.a;
        vec3 hsv = rgb2hsv(color.rgb);
        hsv.y = mix(hsv.y, 0.0, oppositeNoise * uSaturateOffset);
        color.rgb = hsv2rgb(hsv);
        color.rgb += oppositeNoise * uLightOffset;
        color.a = clamp(color.a, 0.0, 1.0);
        color.a *= uAlphaMulti;
        color += (10.0 / 255.0) * gradientNoise(fragCoord.xy) - (5.0 / 255.0);
        return vec4(color.rgb * color.a, color.a);
    }
"""
