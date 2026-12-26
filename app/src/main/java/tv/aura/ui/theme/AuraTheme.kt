package tv.aura.ui.theme

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot

object Aura {
    val Obsidian = Color(0xFF060608)
    val Glass = Color(0xFF101014).copy(alpha = 0.78f)
    val GlassElevated = Color(0xFF1A1A20).copy(alpha = 0.85f)
    val Hover = Color.White.copy(alpha = 0.08f)
    val ActiveFill = Color.White.copy(alpha = 0.14f)
    val Hairline = Color.White.copy(alpha = 0.12f)
    val BorderFocus = Color.White.copy(alpha = 0.62f)

    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
    val TextDim = TextSecondary

    val Live = Color(0xFFFF453A)
    val LiveText = Color(0xFFFF6961)
    val Cyan = Color(0xFF38BDF8)
    val Emerald = Color(0xFF30D158)
    val Gold = Color(0xFFFFD60A)
    val Violet = Color(0xFFBF5AF2)
    val Amber = Color(0xFFFF9F0A)
    val Indigo = Color(0xFF6366F1)
    val InkOnWhite = Color(0xFF09090B)

    val Major = RoundedCornerShape(24.dp)
    val RowShape = RoundedCornerShape(14.dp)
    val Pill = RoundedCornerShape(999.dp)
}

@Composable
fun AText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Aura.TextPrimary,
    size: TextUnit = 14.sp,
    weight: FontWeight = FontWeight.Normal,
    mono: Boolean = false,
    maxLines: Int = 1,
) = BasicText(
    text, modifier,
    style = TextStyle(
        color = color, fontSize = size, fontWeight = weight,
        fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
    ),
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

/** Tinted glass without backdrop blur: safe inside scrolling lists and on older TVs. */
fun Modifier.glass(shape: Shape = Aura.Major): Modifier =
    this.clip(shape).background(Aura.Glass).border(1.dp, Aura.Hairline, shape)

/** API 31+ only; blurs this layer's own content. Use on decorative layers, never per row. */
fun Modifier.blurSafe(radiusPx: Float = 60f): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.graphicsLayer {
            renderEffect = RenderEffect
                .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    } else this

@Composable
fun AuraBackground(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Aura.Obsidian).drawBehind {
            drawRect(Brush.linearGradient(
                0f to Color(0xFF09090C), 0.55f to Color(0xFF050507), 1f to Color(0xFF0B0B0F),
                start = Offset.Zero, end = Offset(size.width, size.height)))
            fun glow(cx: Float, cy: Float, c: Color, a: Float) {
                val dx = maxOf(cx, 1 - cx) * size.width
                val dy = maxOf(cy, 1 - cy) * size.height
                drawRect(Brush.radialGradient(
                    listOf(c.copy(alpha = a), Color.Transparent),
                    center = Offset(size.width * cx, size.height * cy),
                    radius = hypot(dx, dy) * 0.45f))
            }
            glow(0.75f, 0.24f, Aura.Cyan, 0.12f)
            glow(0.18f, 0.85f, Aura.Violet, 0.10f)
        },
    ) { content() }
}
