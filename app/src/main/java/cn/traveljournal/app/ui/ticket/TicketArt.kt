package cn.traveljournal.app.ui.ticket

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.ui.glass.LocalGlassLevel

/* ================= 票面纸张 ================= */

/** 票根纸色。浅色像真的纸，深色像一张深色卡纸，都比玻璃更"实"，一眼能分出层次 */
data class TicketColors(
    val top: Color,
    val bottom: Color,
    val ink: Color,
    val inkSoft: Color,
    val hairline: Color
)

@Composable
fun rememberTicketColors(): TicketColors {
    val dark = isSystemInDarkTheme()
    return remember(dark) {
        if (dark) TicketColors(
            top = Color(0xFF1B212B), bottom = Color(0xFF0D1219),
            ink = Color(0xFFF3F6FB), inkSoft = Color(0xFFF3F6FB).copy(alpha = 0.56f),
            hairline = Color.White.copy(alpha = 0.05f)
        ) else TicketColors(
            top = Color(0xFFFFFFFF), bottom = Color(0xFFF0F4FB),
            ink = Color(0xFF111A27), inkSoft = Color(0xFF111A27).copy(alpha = 0.55f),
            hairline = Color(0xFF0B1B33).copy(alpha = 0.05f)
        )
    }
}

/** 纸张底纹：竖向渐变 + 极细横纹 + 顶部色条。横纹只和 y 有关，所以正票与副票拼在一起是连续的 */
fun Modifier.ticketPaper(
    colors: TicketColors,
    accent: Color,
    accentBar: Boolean = true
): Modifier = composed {
    val level = LocalGlassLevel.current
    this.drawBehind {
        drawRect(Brush.verticalGradient(listOf(colors.top, colors.bottom)))

        var y = 2.5.dp.toPx()
        val step = 3.6.dp.toPx()
        while (y < size.height) {
            drawLine(colors.hairline, Offset(0f, y), Offset(size.width, y), 0.7.dp.toPx())
            y += step
        }
        if (accentBar) {
            drawRect(accent.copy(alpha = 0.9f), size = Size(size.width, 3.dp.toPx()))
        }
        if (level == GlassLevel.RICH) {
            // 顶档加一道斜向掠光，纸面有一点涂布纸的反光
            drawRect(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.13f), Color.Transparent),
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.85f, size.height * 0.95f)
                )
            )
        }
    }
}

/** 撕线：一列虚线。撕开之后线随着纸纤维一起消失 */
fun Modifier.perforation(side: TearSide, color: Color, alpha: Float): Modifier = drawBehind {
    if (alpha <= 0.01f) return@drawBehind
    val x = if (side == TearSide.Right) size.width - 0.7.dp.toPx() else 0.7.dp.toPx()
    val dash = 3.6.dp.toPx()
    val gap = 3.8.dp.toPx()
    var y = 8.dp.toPx()
    while (y < size.height - 8.dp.toPx()) {
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(x, y),
            end = Offset(x, (y + dash).coerceAtMost(size.height)),
            strokeWidth = 1.4.dp.toPx()
        )
        y += dash + gap
    }
}

/* ================= 撕口形状 ================= */

enum class TearSide { Left, Right, None }

/**
 * 票面单片的轮廓。
 *
 * 登机牌的撕线是从上边缘直贯到下边缘的，所以正票那一侧是**直角**，
 * 只有外侧的三个角是圆的；副票同理。撕开时内侧边缘变成锯齿，
 * 齿高由 [amplitude] 控制，为 0 时两片严丝合缝地拼成一张完整的卡片。
 */
class TicketPieceShape(
    private val corner: Dp = 22.dp,
    private val tearSide: TearSide = TearSide.None,
    private val teeth: Int = 9,
    private val amplitude: Dp = 0.dp,
    private val smoothing: Float = 0.5f
) : Shape {

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Generic(Path())
        val r = with(density) { corner.toPx() }.coerceAtMost(minOf(w, h) / 2f)
        val a = with(density) { amplitude.toPx() }.coerceIn(0f, w * 0.16f)
        val s = smoothing
        val p = Path()

        when (tearSide) {
            TearSide.Right -> {
                p.moveTo(r, 0f)
                p.lineTo(w, 0f)
                tornEdge(p, x = w, h = h, dir = -1f, a = a, teeth = teeth)
                p.lineTo(r, h)
                p.cubicTo(r - r * s, h, 0f, h - r + r * s, 0f, h - r)
                p.lineTo(0f, r)
                p.cubicTo(0f, r - r * s, r - r * s, 0f, r, 0f)
            }
            TearSide.Left -> {
                p.moveTo(0f, 0f)
                tornEdge(p, x = 0f, h = h, dir = 1f, a = a, teeth = teeth)
                p.lineTo(w - r, h)
                p.cubicTo(w - r + r * s, h, w, h - r + r * s, w, h - r)
                p.lineTo(w, r)
                p.cubicTo(w, r - r * s, w - r + r * s, 0f, w - r, 0f)
                p.close()
            }
            TearSide.None -> {
                p.moveTo(r, 0f)
                p.lineTo(w - r, 0f)
                p.cubicTo(w - r + r * s, 0f, w, r - r * s, w, r)
                p.lineTo(w, h - r)
                p.cubicTo(w, h - r + r * s, w - r + r * s, h, w - r, h)
                p.lineTo(r, h)
                p.cubicTo(r - r * s, h, 0f, h - r + r * s, 0f, h - r)
                p.lineTo(0f, r)
                p.cubicTo(0f, r - r * s, r - r * s, 0f, r, 0f)
            }
        }
        p.close()
        return Outline.Generic(p)
    }

    private fun tornEdge(p: Path, x: Float, h: Float, dir: Float, a: Float, teeth: Int) {
        p.lineTo(x, 0f)
        val step = h / teeth
        for (i in 1 until teeth) {
            val bite = if (i % 2 == 1) a else a * 0.18f
            p.lineTo(x + dir * bite, step * i)
        }
        p.lineTo(x + dir * a * 0.85f, h)
    }
}

/* ================= 条码 ================= */

/** 票面条码。只负责好看，读不出任何信息 */
@Composable
fun Barcode(
    bits: List<Boolean>,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 22.dp
) {
    Canvas(modifier.height(height)) {
        if (bits.isEmpty()) return@Canvas
        val slot = size.width / bits.size
        bits.forEachIndexed { i, on ->
            if (!on) return@forEachIndexed
            val w = slot * if (i % 4 == 0) 0.92f else 0.58f
            drawRect(
                color = color,
                topLeft = Offset(i * slot, 0f),
                size = Size(w, size.height)
            )
        }
    }
}

/* ================= 图形：小票根图标 / 集票箱 ================= */

/** 12~16dp 用的小票根图标：圆角矩形 + 两侧半圆缺口 + 一条虚线 */
@Composable
fun TicketGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val r = h * 0.16f
        val tearX = w * 0.7f
        val stroke = 1.35.dp.toPx()

        val path = Path().apply {
            moveTo(r, 0f)
            lineTo(tearX - r * 0.5f, 0f)
            lineTo(tearX - r * 0.5f, h * 0.16f)
            lineTo(tearX + r * 0.5f, h * 0.16f)
            lineTo(tearX + r * 0.5f, 0f)
            lineTo(w - r, 0f)
            cubicTo(w, 0f, w, r, w, r)
            lineTo(w, h - r)
            cubicTo(w, h, w - r, h, w - r, h)
            lineTo(r, h)
            cubicTo(0f, h, 0f, h - r, 0f, h - r)
            lineTo(0f, r)
            cubicTo(0f, 0f, r, 0f, r, 0f)
            close()
        }
        drawPath(path, color, style = Stroke(width = stroke))
        // 撕线
        var y = h * 0.3f
        while (y < h * 0.86f) {
            drawLine(
                color = color.copy(alpha = color.alpha * 0.7f),
                start = Offset(tearX, y),
                end = Offset(tearX, (y + h * 0.1f).coerceAtMost(h)),
                strokeWidth = stroke * 0.9f
            )
            y += h * 0.18f
        }
    }
}

/**
 * 集票箱：一只开了口的收纳盒，槽里立着几张票根。
 * 撕下的正票会掉进这里，所以它既是插画，也是撕票动画的落点。
 */
@Composable
fun TicketBoxArt(
    accent: Color,
    modifier: Modifier = Modifier,
    count: Int = 0,
    lift: Float = 0f
) {
    val dark = isSystemInDarkTheme()
    val paper = if (dark) Color(0xFFEDF1F8) else Color(0xFFFFFFFF)
    val line = if (dark) Color(0xFF0B1220) else Color(0xFF243447)

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val boxTop = h * 0.42f
        val boxBottom = h * 0.88f
        val left = w * 0.05f
        val right = w * 0.95f
        val bodyW = right - left
        val bodyH = boxBottom - boxTop
        val radius = h * 0.15f
        val rimH = h * 0.1f

        // 地面投影
        drawOval(
            color = Color(0xFF0A1220).copy(alpha = if (dark) 0.42f else 0.12f),
            topLeft = Offset(w * 0.12f, h * 0.83f),
            size = Size(w * 0.76f, h * 0.12f)
        )

        // 槽里的票根：最多三张，越多露得越满
        val visible = when {
            count <= 0 -> 0
            count == 1 -> 1
            count == 2 -> 2
            else -> 3
        }
        for (i in 0 until visible) {
            val rel = i - (visible - 1) / 2f
            val off = rel * w * 0.135f
            val rot = rel * 7f
            rotate(rot, pivot = Offset(cx + off, boxTop + rimH * 0.5f)) {
                val tw = w * 0.19f
                val th = h * 0.36f
                val x = cx + off - tw / 2f
                val y = boxTop - th + rimH * 0.35f - i * h * 0.015f - lift * h * 0.09f
                drawRoundRect(
                    color = paper,
                    topLeft = Offset(x, y),
                    size = Size(tw, th),
                    cornerRadius = CornerRadius(h * 0.028f)
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.75f),
                    topLeft = Offset(x, y),
                    size = Size(tw, h * 0.045f),
                    cornerRadius = CornerRadius(h * 0.022f)
                )
                // 票面两道细线，远看像字
                drawRect(
                    color = line.copy(alpha = 0.16f),
                    topLeft = Offset(x + tw * 0.16f, y + th * 0.34f),
                    size = Size(tw * 0.68f, h * 0.014f)
                )
                drawRect(
                    color = line.copy(alpha = 0.1f),
                    topLeft = Offset(x + tw * 0.16f, y + th * 0.48f),
                    size = Size(tw * 0.46f, h * 0.014f)
                )
            }
        }

        // 空箱时画三张虚线票影，说明它在等票
        if (visible == 0) {
            for (i in -1..1) {
                rotate(i * 8f, pivot = Offset(cx, boxTop)) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.3f),
                        topLeft = Offset(cx + i * w * 0.105f - w * 0.085f, boxTop - h * 0.2f),
                        size = Size(w * 0.17f, h * 0.26f),
                        cornerRadius = CornerRadius(h * 0.028f),
                        style = Stroke(
                            width = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(3.dp.toPx(), 3.dp.toPx())
                            )
                        )
                    )
                }
            }
        }

        // 盒身
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(accent, accent.copy(alpha = 0.9f), accent.copy(alpha = 0.74f)),
                startY = boxTop,
                endY = boxBottom
            ),
            topLeft = Offset(left, boxTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(radius)
        )
        // 口沿：顶部一条更亮的横带，盒子才有"厚度"
        drawRoundRect(
            color = Color.White.copy(alpha = if (dark) 0.16f else 0.26f),
            topLeft = Offset(left, boxTop),
            size = Size(bodyW, rimH),
            cornerRadius = CornerRadius(radius)
        )
        drawLine(
            color = Color.White.copy(alpha = 0.34f),
            start = Offset(left + radius * 0.5f, boxTop + rimH),
            end = Offset(right - radius * 0.5f, boxTop + rimH),
            strokeWidth = 1.dp.toPx()
        )

        // 投票口
        val slotW = w * 0.5f
        drawRoundRect(
            color = Color(0xFF060D18).copy(alpha = 0.55f),
            topLeft = Offset(cx - slotW / 2f, boxTop + rimH * 0.28f),
            size = Size(slotW, rimH * 0.46f),
            cornerRadius = CornerRadius(rimH * 0.3f)
        )

        // 左侧受光
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.2f), Color.Transparent),
                start = Offset(left, boxTop),
                end = Offset(right, boxBottom)
            ),
            topLeft = Offset(left, boxTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(radius)
        )
        // 边缘细线
        drawRoundRect(
            color = Color.White.copy(alpha = 0.34f),
            topLeft = Offset(left, boxTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(radius),
            style = Stroke(width = 1.dp.toPx())
        )
        // 底部压暗
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color(0xFF061020).copy(alpha = 0.3f)),
                startY = boxTop,
                endY = boxBottom
            ),
            topLeft = Offset(left, boxTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(radius)
        )
    }
}
