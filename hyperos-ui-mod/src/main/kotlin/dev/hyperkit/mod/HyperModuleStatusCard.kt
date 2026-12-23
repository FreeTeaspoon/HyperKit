package dev.hyperkit.mod

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

enum class HyperModuleTone {
    Success,
    Warning,
    Failure,
    Neutral,
}

/**
 * Shared status hero card for LSPosed / Xposed module settings apps, matching the
 * HyperOS Tweaks geometry (170 dp watermark icon offset at 50 dp, 38 dp with Tilt feedback).
 */
@Composable
fun HyperModuleStatusCard(
    title: String,
    summary: String,
    detail: String,
    tone: HyperModuleTone,
    iconPainter: Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val background = when (tone) {
        HyperModuleTone.Success -> if (dark) Color(0xFF1A3825) else Color(0xFFDFFAE4)
        HyperModuleTone.Failure -> if (dark) Color(0xFF381A1A) else Color(0xFFFAEEEE)
        HyperModuleTone.Warning -> if (dark) Color(0xFF3B3019) else Color(0xFFFFF3D6)
        HyperModuleTone.Neutral -> MiuixTheme.colorScheme.surfaceContainer
    }
    val iconColor = when (tone) {
        HyperModuleTone.Success -> Color(0xFF36D167)
        HyperModuleTone.Failure -> Color(0xFFD13636)
        HyperModuleTone.Warning -> if (dark) Color(0xFFE5AE43) else Color(0xFFB78119)
        HyperModuleTone.Neutral -> MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f)
    }
    val textColor = MiuixTheme.colorScheme.onSurface
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(color = background),
        onClick = onClick,
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Tilt,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.matchParentSize().offset(x = 50.dp, y = 38.dp), contentAlignment = Alignment.BottomEnd) {
                Icon(
                    painter = iconPainter,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(170.dp),
                )
            }
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                Spacer(Modifier.height(2.dp))
                Text(
                    summary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = textColor.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(36.dp))
                Text(
                    detail,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = textColor.copy(alpha = 0.8f),
                )
            }
        }
    }
}
