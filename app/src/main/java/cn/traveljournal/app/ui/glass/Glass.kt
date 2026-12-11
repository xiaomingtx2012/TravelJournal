package cn.traveljournal.app.ui.glass

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.GlassLevel
import kotlin.math.hypot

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

/** 全局画质档位：低端机把模糊、噪点、色散整体关掉，避免掉帧 */
val LocalGlassLevel = staticCompositionLocalOf { GlassLevel.BALANCED }

/**
 * 弹窗里的玻璃要「厚」一点。
 *
 * 页面上的卡片是半透的——背后是自己的背景光，透出来好看。
 * 但弹窗背后压着一整屏行程卡片，字叠字就会糊成一片，所以弹窗内的玻璃
 * 先铺一层近乎不透明的底，只保留高光、颗粒和边框这些玻璃特征。
 */
val LocalSolidGlass = staticCompositionLocalOf { false }

fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = Color.White,
    strength: Float = 1f,
    elevation: Dp = 16.dp,
    tintAlpha: Float = 1f,
    cornerRadiusPx: Float = 26f
): Modifier = composed {
    val level = LocalGlassLevel.current
    val dark = isSystemInDarkTheme()
    val solidGlass = LocalSolidGlass.current

    // 低端机把玻璃做"实"一点：透出的背景少，看起来依然干净，但不需要任何模糊
    val solid = when (level) {
        GlassLevel.SMOOTH -> 0.18f
        GlassLevel.BALANCED -> 0f
        GlassLevel.RICH -> -0.04f
    }
    val topA = ((if (dark) 0.16f else 0.34f) + solid) * strength * tintAlpha
    val midA = ((if (dark) 0.08f else 0.16f) + solid * 0.7f) * strength * tintAlpha
    val lowA = ((if (dark) 0.04f else 0.08f) + solid * 0.5f) * strength * tintAlpha
    val shadowElev = if (level == GlassLevel.SMOOTH) elevation * 0.4f else elevation
    val grain = rememberGlassGrain(dark)
    val sheen = rememberGlassSheen(enabled = level == GlassLevel.RICH)

    this
        .shadow(
            elevation = shadowElev,
            shape = shadowShapeOf(shape),
            clip = false,
            ambientColor = Color(0xFF16233D).copy(alpha = if (dark) 0.5f else 0.2f),
            spotColor = Color(0xFF16233D).copy(alpha = if (dark) 0.55f else 0.24f)
        )
        .clip(shape)
        .drawBehind {
            // ⓪ 弹窗专用：一层近乎不透明的底，把背后的行程卡片彻底挡住
            if (solidGlass) {
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            if (dark) Color(0xFF1A2130) else Color(0xFFFDFDFF),
                            if (dark) Color(0xFF0F141D) else Color(0xFFF2F6FD)
                        )
                    )
                )
            }
            // ① 主材质：自上而下的通透渐变（玻璃本体）
            drawRect(
                Brush.verticalGradient(
                    0f to tint.copy(alpha = topA),
                    0.46f to tint.copy(alpha = midA),
                    1f to tint.copy(alpha = lowA)
                )
            )
            // ② 左上入射光：一条沿对角线压下来的柔和高光
            drawRect(
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = (if (dark) 0.15f else 0.46f) * strength),
                    0.22f to Color.White.copy(alpha = (if (dark) 0.04f else 0.11f) * strength),
                    0.55f to Color.Transparent,
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.92f, size.height * 1.05f)
                )
            )
            // ③ 底部内阴影：给出玻璃的厚度，不再是平铺的色块
            drawRect(
                Brush.verticalGradient(
                    0.6f to Color.Transparent,
                    1f to Color(0xFF0A1220).copy(alpha = if (dark) 0.3f else 0.075f)
                )
            )
            // ④ 磨砂颗粒：缓存纹理平铺，比逐点画圆快一个数量级
            if (level != GlassLevel.SMOOTH) {
                grain?.let {
                    drawRect(brush = ShaderBrush(it), alpha = if (dark) 0.5f else 0.38f)
                }
            }
            // ⑤ 边缘折射：环境色从下缘两侧渗进玻璃
            drawRoundRect(
                brush = Brush.linearGradient(
                    0f to Color(0xFF6EA8FF).copy(alpha = if (dark) 0.1f else 0.14f),
                    0.45f to Color.Transparent,
                    1f to Color(0xFF5FE3D0).copy(alpha = if (dark) 0.08f else 0.12f),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                cornerRadius = CornerRadius(cornerRadiusPx.dp.toPx()),
                style = Stroke(width = 5.dp.toPx())
            )
            // ⑥ 内缘：1.2px 的白色细线，玻璃与内容的"切割面"
            val inset = 1.1.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = if (dark) 0.14f else 0.34f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = CornerRadius(cornerRadiusPx.dp.toPx()),
                style = Stroke(width = inset * 1.2f)
            )
            // ⑦ 顶部锐利高光（最像玻璃的一笔）
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (dark) 0.5f else 0.88f),
                        Color.Transparent
                    ),
                    0.18f,
                    0.82f
                ),
                start = Offset(cornerRadiusPx.dp.toPx() * 0.7f, 0.75.dp.toPx()),
                end = Offset(size.width - cornerRadiusPx.dp.toPx() * 0.7f, 0.75.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
            if (level == GlassLevel.RICH) {
                // ⑧ 边缘色散：高光两侧偏红/偏青，模拟厚玻璃的折射错位
                drawEdgeDispersion(dark, cornerRadiusPx.dp.toPx())
                // ⑨ 右上角点状镜面光斑
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = if (dark) 0.2f else 0.5f), Color.Transparent),
                        center = Offset(size.width * 0.84f, size.height * 0.05f),
                        radius = size.width * 0.32f
                    ),
                    radius = size.width * 0.32f,
                    center = Offset(size.width * 0.84f, size.height * 0.05f)
                )
            }
            // ⑩ 缓慢扫过的高光（只有顶档才动，避免低端机一直在重绘）
            if (sheen != null) {
                val edge = size.width * 0.32f
                val cx = -edge + sheen.value * (size.width + edge * 2)
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = if (dark) 0.05f else 0.1f), Color.Transparent),
                        start = Offset(cx - edge, 0f),
                        end = Offset(cx + edge, size.height * 0.5f)
                    )
                )
            }
        }
        .drawWithContent {
            drawContent()
            // ⑪ 覆盖在内容上的反射层（很轻，保证文字可读）
            drawRect(
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.045f else 0.08f),
                    0.32f to Color.Transparent,
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.68f, size.height * 0.5f)
                )
            )
        }
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (dark) 0.5f else 0.9f),
                    Color.White.copy(alpha = if (dark) 0.07f else 0.2f),
                    Color.White.copy(alpha = if (dark) 0.34f else 0.62f)
                )
            ),
            shape = shape
        )
}

/** 沿着左右两条竖边画 1px 的红/青偏移线，模拟色散。只画边缘，几乎零成本 */
private fun DrawScope.drawEdgeDispersion(dark: Boolean, r: Float) {
    val a = if (dark) 0.16f else 0.2f
    val w = 0.9.dp.toPx()
    drawLine(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color(0xFFFF6B6B).copy(alpha = a), Color.Transparent),
            0.15f, 0.9f
        ),
        start = Offset(w, r * 0.7f),
        end = Offset(w, size.height - r * 0.7f),
        strokeWidth = w
    )
    drawLine(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color(0xFF4FD8FF).copy(alpha = a), Color.Transparent),
            0.1f, 0.85f
        ),
        start = Offset(size.width - w, r * 0.7f),
        end = Offset(size.width - w, size.height - r * 0.7f),
        strokeWidth = w
    )
}

/**
 * 磨砂颗粒纹理：一次性生成 64×64 的随机噪点图，靠 ImageShader 平铺。
 * 之前是每 9dp 画一个小圆，一屏玻璃要画上千个 drawCircle，是低端机掉帧的主因之一。
 *
 * 位图和 Shader 放在进程级缓存里：一屏二十张卡片只生成一次，避免各自持有一份 16KB 位图。
 */
private object GlassGrain {
    private var lightBmp: Bitmap? = null
    private var darkBmp: Bitmap? = null
    private var lightShader: android.graphics.Shader? = null
    private var darkShader: android.graphics.Shader? = null

    @Synchronized
    fun of(dark: Boolean): android.graphics.Shader? {
        val cached = if (dark) darkShader else lightShader
        if (cached != null) return cached
        val shader = runCatching {
            val size = 64
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val rnd = java.util.Random(7)
            val base = if (dark) 255 else 30
            val arr = IntArray(size * size) {
                if (rnd.nextFloat() < 0.55f) 0 else {
                    val a = 6 + rnd.nextInt(16)
                    (a shl 24) or (base shl 16) or (base shl 8) or base
                }
            }
            bmp.setPixels(arr, 0, size, 0, 0, size, size)
            // Bitmap 必须一直被引用，否则 Shader 会失效
            if (dark) darkBmp = bmp else lightBmp = bmp
            ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated)
        }.getOrNull()
        if (dark) darkShader = shader else lightShader = shader
        return shader
    }
}

@Composable
private fun rememberGlassGrain(dark: Boolean): android.graphics.Shader? =
    remember(dark) { GlassGrain.of(dark) }

/** 顶档的扫光：12 秒一次，线性循环 */
@Composable
private fun rememberGlassSheen(enabled: Boolean): State<Float>? {
    if (!enabled) return null
    val transition = rememberInfiniteTransition(label = "glassSheen")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen"
    )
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
    val level = LocalGlassLevel.current
    val base = modifier.liquidGlass(shape, tint, 1f, elevation)
    if (onClick == null) {
        Box(modifier = base, content = content)
    } else {
        // 按下时整块玻璃轻微回弹收缩，抬起弹回，点击手感更接近实体按键
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed && level != GlassLevel.SMOOTH) 0.975f else 1f,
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
    size: Dp = 44.dp,
    onClick: () -> Unit
) {
    val level = LocalGlassLevel.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && level != GlassLevel.SMOOTH) 0.9f else 1f,
        spring(stiffness = 700f), label = "s"
    )
    Box(
        Modifier
            .size(size)
            .graphicsLayerScale(scale)
            .liquidGlass(CircleShape, elevation = 10.dp, cornerRadiusPx = size.value / 2f)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = if (enabled) tintColor else tintColor.copy(alpha = 0.3f),
            modifier = Modifier.size(size * 0.43f))
    }
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
    danger: Boolean = false,
    icon: ImageVector? = null,
    loading: Boolean = false
) {
    val level = LocalGlassLevel.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && level != GlassLevel.SMOOTH) 0.96f else 1f,
        spring(stiffness = 650f), label = "btn"
    )
    val primary = MaterialTheme.colorScheme.primary
    // 危险操作（删除等）用系统红，和其它按钮区分开
    val fill = if (danger) Color(0xFFFF453A) else primary

    Box(
        modifier
            .graphicsLayerScale(scale)
            .then(
                if (accent || danger) Modifier
                    .shadow(14.dp, RoundedCornerShape(50),
                        ambientColor = fill.copy(alpha = 0.4f), spotColor = fill.copy(alpha = 0.45f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(fill, fill.copy(red = fill.red * 0.84f, green = fill.green * 0.88f, blue = fill.blue * 0.98f))))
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
                    color = if (accent || danger) Color.White else primary
                )
                Spacer(Modifier.width(8.dp))
            }
            if (icon != null) {
                Icon(icon, null, tint = if (accent || danger) Color.White else primary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text,
                color = when {
                    accent || danger -> Color.White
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
    val level = LocalGlassLevel.current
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
    val level = LocalGlassLevel.current
    // 低端机不做缩放，只淡入，省一次每帧的图层变换
    val zoom = level != GlassLevel.SMOOTH
    val inspecting = LocalInspectionMode.current
    var shown by remember { mutableStateOf(inspecting) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown || !zoom) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "popupScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = if (level == GlassLevel.SMOOTH) 110 else 170),
        label = "popupAlpha"
    )
    Box(
        Modifier.graphicsLayer {
            scaleX = scale; scaleY = scale; this.alpha = alpha
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        }
    ) { content() }
}


/**
 * 玻璃确认框：用于删除这类不可撤销的操作。
 * 之前列表里的删除是「点一下立刻消失」，误触就找不回来了。
 */
@Composable
fun GlassConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    cancelText: String,
    danger: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        PopupEnter {
            CompositionLocalProvider(LocalSolidGlass provides true) {
                GlassCard(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                    shape = SquircleShape(30.dp), elevation = 28.dp
                ) {
                    Column(Modifier.fillMaxWidth().padding(22.dp)) {
                        Text(
                            title, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp, color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            body, fontSize = 13.5.sp, lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassButton(cancelText, onClick = onDismiss, modifier = Modifier.weight(1f))
                            GlassButton(
                                confirmText, onClick = onConfirm, modifier = Modifier.weight(1f),
                                accent = !danger, danger = danger
                            )
                        }
                    }
                }
            }
        }
    }
}
