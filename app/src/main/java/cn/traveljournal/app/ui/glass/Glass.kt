package cn.traveljournal.app.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


/* ---------- iOS 连续圆角（squircle） ---------- */
class SquircleShape(
    val corner: Dp = 28.dp,
    private val smoothing: Float = 0.62f
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { corner.toPx() }.coerceAtMost(size.minDimension / 2f)
        val s = smoothing.coerceIn(0f, 1f)
        val p = Path()
        val x0 = 0f; val y0 = 0f
        val x1 = size.width; val y1 = size.height
        p.moveTo(x0 + r, y0)
        p.lineTo(x1 - r, y0)
        p.cubicTo(x1 - r + r * s, y0, x1, y0 + r - r * s, x1, y0 + r)
        p.lineTo(x1, y1 - r)
        p.cubicTo(x1, y1 - r + r * s, x1 - r + r * s, y1, x1 - r, y1)
        p.lineTo(x0 + r, y1)
        p.cubicTo(x0 + r - r * s, y1, x0, y1 - r + r * s, x0, y1 - r)
        p.lineTo(x0, y0 + r)
        p.cubicTo(x0, y0 + r - r * s, x0 + r - r * s, y0, x0 + r, y0)
        p.close()
        return Outline.Generic(p)
    }
}

@Composable
fun squircle(radius: Dp = 28.dp, smoothing: Float = 0.62f): Shape = remember(radius, smoothing) {
    SquircleShape(radius, smoothing)
}

/* ================= 液态玻璃 ================= */

fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = Color.White,
    strength: Float = 1f,
    elevation: Dp = 16.dp,
    tintAlpha: Float = 1f,
    cornerRadiusPx: Float = 26f
): Modifier = composed {
    val dark = isSystemInDarkTheme()
    val topA = (if (dark) 0.16f else 0.34f) * strength * tintAlpha
    val midA = (if (dark) 0.08f else 0.16f) * strength * tintAlpha
    val lowA = (if (dark) 0.04f else 0.08f) * strength * tintAlpha
    this
        .shadow(
            elevation = elevation,
            shape = shadowShapeOf(shape),
            clip = false,
            ambientColor = Color(0xFF1B2A4A).copy(alpha = if (dark) 0.55f else 0.22f),
            spotColor = Color(0xFF1B2A4A).copy(alpha = if (dark) 0.6f else 0.26f)
        )
        .clip(shape)
        .drawBehind {
            // ① 主材质：自上而下的通透渐变
            drawRect(
                Brush.verticalGradient(
                    0f to tint.copy(alpha = topA),
                    0.45f to tint.copy(alpha = midA),
                    1f to tint.copy(alpha = lowA)
                )
            )
            // ② 左上镜面高光（光源从上左打入）
            drawRect(
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = (if (dark) 0.16f else 0.5f) * strength),
                    0.28f to Color.White.copy(alpha = (if (dark) 0.03f else 0.1f) * strength),
                    0.6f to Color.Transparent,
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.95f, size.height * 1.15f)
                )
            )
            // ③ 底部收暗，形成玻璃厚度
            drawRect(
                Brush.verticalGradient(
                    0.66f to Color.Transparent,
                    1f to Color(0xFF0B1424).copy(alpha = if (dark) 0.26f else 0.07f)
                )
            )
            // ③.5 边缘折射：背景环境色从玻璃边缘渗上来
            drawRoundRect(
                brush = Brush.linearGradient(
                    0f to Color(0xFF6EA8FF).copy(alpha = if (dark) 0.10f else 0.16f),
                    0.45f to Color.Transparent,
                    1f to Color(0xFF5FE3D0).copy(alpha = if (dark) 0.08f else 0.14f),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                cornerRadius = CornerRadius(cornerRadiusPx.dp.toPx()),
                style = Stroke(width = 6.dp.toPx())
            )
            // ④ 磨砂颗粒
            frostGrain(this, dark)
            // ⑤ 内缘柔光（玻璃折射边）
            val inset = 1.2.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = if (dark) 0.16f else 0.4f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = CornerRadius(cornerRadiusPx.dp.toPx()),
                style = Stroke(width = inset * 1.4f)
            )
            // ⑤.5 右上角点状镜面光斑
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = if (dark) 0.22f else 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.06f),
                    radius = size.width * 0.34f
                ),
                radius = size.width * 0.34f,
                center = Offset(size.width * 0.82f, size.height * 0.06f)
            )
            // ⑥ 顶边一道锐利高光（最像玻璃的一笔）
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (dark) 0.55f else 0.95f),
                        Color.Transparent
                    )
                ),
                start = Offset(cornerRadiusPx.dp.toPx(), 0.8.dp.toPx()),
                end = Offset(size.width - cornerRadiusPx.dp.toPx(), 0.8.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
        .drawWithContent {
            drawContent()
            // ⑦ 覆盖在内容上的反射层（轻微，保留可读性）
            drawRect(
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.05f else 0.1f),
                    0.30f to Color.Transparent,
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.7f, size.height * 0.5f)
                )
            )
        }
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (dark) 0.55f else 0.95f),
                    Color.White.copy(alpha = if (dark) 0.08f else 0.22f),
                    Color.White.copy(alpha = if (dark) 0.4f else 0.7f)
                )
            ),
            shape = shape
        )
}

private fun frostGrain(scope: DrawScope, dark: Boolean) {
    val a = if (dark) 0.03f else 0.02f
    val step = with(scope) { 9.dp.toPx() }
    val r = with(scope) { 0.55.dp.toPx() }
    var y = 0f
    var i = 0
    while (y < scope.size.height) {
        var x = 0f
        while (x < scope.size.width) {
            if (i % 6 == 0) {
                scope.drawCircle(Color.White.copy(alpha = a), r, Offset(x, y))
            }
            x += step; i++
        }
        y += step
    }
}

/**
 * 阴影用的近似形状：squircle 是 Path 轮廓，投阴影时退化为同半径圆角矩形。
 * 视觉差异不可见（阴影本身是模糊的），但可避开部分渲染器对 Path 阴影的瑕疵。
 */
private fun shadowShapeOf(shape: Shape): Shape = when (shape) {
    is SquircleShape -> RoundedCornerShape(shape.corner)
    else -> shape
}

/* ================= 组件 ================= */

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = SquircleShape(28.dp),
    tint: Color = Color.White,
    elevation: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val base = modifier.liquidGlass(shape, tint, 1f, elevation)
    if (onClick == null) {
        Box(modifier = base, content = content)
    } else {
        // 按下时整块玻璃轻微回弹收缩，抬起弹回，点击手感更接近实体按键
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.975f else 1f,
            animationSpec = spring(dampingRatio = 0.52f, stiffness = 720f),
            label = "glassCardPress"
        )
        Box(
            modifier = base
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clickable(interactionSource = interaction, indication = null) { onClick() },
            content = content
        )
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    enabled: Boolean = true,
    tintColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(stiffness = 700f), label = "s")
    Box(
        Modifier
            .size(44.dp)
            .graphicsLayerScale(scale)
            .liquidGlass(CircleShape, elevation = 10.dp, cornerRadiusPx = 22f)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = if (enabled) tintColor else tintColor.copy(alpha = 0.3f),
            modifier = Modifier.size(19.dp))
    }
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
    icon: ImageVector? = null,
    loading: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = 650f), label = "btn")
    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier
            .graphicsLayerScale(scale)
            .then(
                if (accent) Modifier
                    .shadow(14.dp, RoundedCornerShape(50),
                        ambientColor = primary.copy(alpha = 0.4f), spotColor = primary.copy(alpha = 0.45f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(primary, primary.copy(red = primary.red * 0.82f, green = primary.green * 0.86f, blue = primary.blue * 0.98f))))
                    .border(1.dp, Brush.verticalGradient(listOf(
                        Color.White.copy(alpha = 0.55f), Color.Transparent, Color.White.copy(alpha = 0.18f))),
                        RoundedCornerShape(50))
                else Modifier.liquidGlass(RoundedCornerShape(50), elevation = 8.dp, cornerRadiusPx = 24f)
            )
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (loading) {
                androidx.compose.material3.CircularProgressIndicator(
                    Modifier.size(15.dp), strokeWidth = 2.dp,
                    color = if (accent) Color.White else primary
                )
                Spacer(Modifier.width(8.dp))
            }
            if (icon != null) {
                Icon(icon, null, tint = if (accent) Color.White else primary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text,
                color = when {
                    accent -> Color.White
                    !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                },
                fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = (-0.2).sp
            )
        }
    }
}

@Composable
fun GlassTag(text: String, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .then(
                if (selected) Modifier
                    .shadow(10.dp, RoundedCornerShape(50),
                        ambientColor = primary.copy(alpha = 0.35f), spotColor = primary.copy(alpha = 0.4f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(primary, primary.copy(alpha = 0.86f))))
                    .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(50))
                else Modifier.liquidGlass(RoundedCornerShape(50), elevation = 5.dp, cornerRadiusPx = 20f)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(
            text,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = (-0.1).sp
        )
    }
}

/* ================= 背景：柔和网格光 ================= */

@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val base = if (dark) listOf(Color(0xFF05080F), Color(0xFF0B1220), Color(0xFF08161C))
               else listOf(Color(0xFFF2F6FF), Color(0xFFFBF8FF), Color(0xFFEFFAF7))
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.linearGradient(base, start = Offset(0f, 0f), end = Offset(size.width, size.height)))

        fun glow(color: Color, cx: Float, cy: Float, r: Float, alpha: Float) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), Color.Transparent),
                    center = Offset(size.width * cx, size.height * cy),
                    radius = size.maxDimension * r
                )
            )
        }
        if (dark) {
            glow(Color(0xFF2E6BFF), 0.12f, 0.05f, 0.55f, 0.55f)
            glow(Color(0xFF7A4DFF), 0.95f, 0.22f, 0.5f, 0.4f)
            glow(Color(0xFF12C2B4), 0.5f, 0.92f, 0.6f, 0.28f)
            glow(Color(0xFF1E3A8A), 0.9f, 0.95f, 0.5f, 0.35f)
        } else {
            glow(Color(0xFF7FB0FF), 0.1f, 0.02f, 0.6f, 0.62f)
            glow(Color(0xFFB69BFF), 0.95f, 0.2f, 0.55f, 0.45f)
            glow(Color(0xFF7DE8DA), 0.45f, 0.95f, 0.62f, 0.4f)
            glow(Color(0xFFFFC9A3), 0.98f, 1.0f, 0.45f, 0.3f)
        }
        // 极细网格纹理，增强"玻璃背后的屏幕感"
        val grid = if (dark) Color.White.copy(alpha = 0.012f) else Color(0xFF0A2A55).copy(alpha = 0.014f)
        var x = 0f
        while (x < size.width) { drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f); x += 28.dp.toPx() }
        var y = 0f
        while (y < size.height) { drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f); y += 28.dp.toPx() }
    }
}

/* ================= 工具 ================= */

fun Modifier.graphicsLayerScale(scale: Float): Modifier = this.graphicsLayer {
    scaleX = scale
    scaleY = scale
}

@Composable
fun LiquidTitle(text: String, subtitle: String? = null) {
    Column {
        Text(
            text, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.9).sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (subtitle != null) Text(
            subtitle, fontSize = 13.sp, letterSpacing = (-0.1).sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        )
    }
}


/**
 * 弹窗进场动画：Compose 的 Dialog 窗口是直接弹出来的，这里给内容补一段
 * 「轻微放大 + 淡入」，看起来像是从玻璃面板里浮出来，而不是硬切。
 */
@Composable
fun PopupEnter(content: @Composable () -> Unit) {
    // 快照测试（Paparazzi）里没有动画帧，直接按最终状态渲染，避免截出空白弹窗
    val inspecting = LocalInspectionMode.current
    var shown by remember { mutableStateOf(inspecting) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "popupScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 170),
        label = "popupAlpha"
    )
    Box(
        Modifier.graphicsLayer {
            scaleX = scale; scaleY = scale; this.alpha = alpha
            // 缩放锚点保持在中心，避免弹窗看起来从左上角弹出来
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        }
    ) { content() }
}
