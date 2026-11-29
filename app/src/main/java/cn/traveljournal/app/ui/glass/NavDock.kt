package cn.traveljournal.app.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.ui.i18n.LocalStrings
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/*
 * 悬浮标签栏 —— 按 FlClash（prism_ui NavigationDock）的 iOS 26 规格一比一复刻。
 *
 * 几何（单位 dp，均取自 prism_ui/lib/navigation_dock.dart）：
 *   · 条高 62，内边距 4，两侧留白 21，图标 28，文字 10sp/行高 12，图标与文字间距 1
 *   · 每格宽 (条宽 - 8) / 个数，条宽 = 个数 × 86 + 16（三个标签即 274）
 *   · 选中"透镜"比格宽多出 4（两侧各压邻居 2），静止时高度等于内高（54）
 *
 * 动效：
 *   · 透镜在格子间用弹簧位移（带一点回弹），按下时整体放大约 5.8%、透镜抬升
 *     8dp 并放大 16%，透镜内的内容随之放大 1.16 倍
 *   · 手指在条上拖动，透镜跟手滑动，越过两端有橡皮筋阻力，每跨一格触发一次触感
 *   · 透镜快速移动时按速度做横向拉伸 / 纵向压扁（果冻），停下自然回弹
 *   · 顶档还会在指尖位置亮起一圈柔光，抬起后扩散消失
 *
 * 三档画质都保留"透镜位移 + 颜色过渡"这一层，低端机只去掉位移规模、果冻和光晕。
 */

private const val BAR_H = 62f
private const val BAR_PAD = 4f
private const val CELL_MAX = 86f
private const val EDGE_MARGIN = 21f
private const val LENS_OVERHANG = 4f
private const val LENS_GROW = 8f
private const val ICON_SIZE = 28f
private const val LABEL_SIZE = 10f
private const val LABEL_LEADING = 12f
private const val CONTENT_GAP = 1f
private const val OVERDRAG = 0.35f

data class DockItem(val label: String, val icon: ImageVector)

/** 主界面底部三个标签，文案跟随语言切换 */
@Composable
fun GlassTabBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    NavDock(
        items = listOf(
            DockItem(s.tabTrips, Icons.AutoMirrored.Filled.List),
            DockItem(s.tabMap, Icons.Default.Place),
            DockItem(s.tabMe, Icons.Default.Person)
        ),
        selectedIndex = selected,
        onSelect = onSelect,
        modifier = modifier
    )
}

@Composable
fun NavDock(
    items: List<DockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val level = LocalGlassLevel.current
    val dark = isSystemInDarkTheme()
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rich = level == GlassLevel.RICH
    val smooth = level == GlassLevel.SMOOTH

    // 透镜位置（单位：格，可以是小数，越界时被橡皮筋压回来）
    val lens = remember { Animatable(selectedIndex.toFloat()) }
    val lift = remember { Animatable(0f) }      // 按下抬升 0..1
    val swell = remember { Animatable(0f) }     // 整条回弹 0..1
    val stretch = remember { Animatable(0f) }   // 越界拉伸（占宽度的比例）
    val glow = remember { Animatable(0f) }      // 指尖光晕 0..1
    val jelly = remember { mutableFloatStateOf(0f) }
    var glowAt by remember { mutableStateOf(Offset.Zero) }

    val travel: AnimationSpec<Float> = if (smooth) {
        tween(170, easing = FastOutSlowInEasing)
    } else if (level == GlassLevel.BALANCED) {
        spring(dampingRatio = 0.86f, stiffness = 280f)
    } else {
        spring(dampingRatio = 0.78f, stiffness = 210f)
    }
    val pressSpring = spring<Float>(dampingRatio = 0.6f, stiffness = 320f)
    val liftSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 420f)

    // 外部切换（点按、代码切页）统一从这里收口
    LaunchedEffect(selectedIndex) {
        lens.animateTo(selectedIndex.toFloat(), travel)
    }

    // 果冻：透镜速度的平滑跟随，只在顶档开启
    LaunchedEffect(level) {
        if (!rich) {
            jelly.floatValue = 0f
            return@LaunchedEffect
        }
        var last = lens.value
        var lastAt = 0L
        snapshotFlow { lens.value }.collect { v ->
            val now = System.nanoTime()
            if (lastAt != 0L) {
                val dt = ((now - lastAt) / 1_000_000f).coerceIn(0.5f, 40f)
                val speed = abs(v - last) / dt * 1000f          // 格/秒
                val target = if (smooth) 0f else 0.2f * saturate(speed / 3f)
                // 一阶低通，速度降下来自己也跟着回落
                jelly.floatValue = jelly.floatValue + (target - jelly.floatValue) * 0.35f
            }
            last = v
            lastAt = now
        }
    }

    BoxWithConstraints(modifier) {
        val barW = minOf((items.size * CELL_MAX + BAR_PAD * 4).dp, maxWidth - (EDGE_MARGIN * 2).dp)
        val cellW = (barW - (BAR_PAD * 2).dp) / items.size
        val barH = BAR_H.dp
        var widthPx by remember { mutableIntStateOf(0) }

        Box(
            Modifier
                .width(barW)
                .height(barH)
                .onSizeChanged { widthPx = it.width }
                // 按下时整条轻微膨胀，抬起弹回（iOS 的 tab bar 按下会整块"呼吸"一下）
                .graphicsLayer {
                    val s = if (smooth) 1f else 1f + 0.058f * swell.value
                    scaleX = s
                    scaleY = s
                }
                .pointerInput(items.size, level) {
                    val padPx = BAR_PAD.dp.toPx()
                    val cellPx = (size.width - padPx * 2) / items.size
                    val lastIdx = items.size - 1
                    val slop = viewConfiguration.touchSlop

                    fun positionAt(x: Float): Float {
                        val raw = (x - padPx - cellPx / 2f) / cellPx
                        return when {
                            raw < 0f -> rubberBand(raw, OVERDRAG)
                            raw > lastIdx -> lastIdx + rubberBand(raw - lastIdx, OVERDRAG)
                            else -> raw
                        }
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startIndex = positionAt(down.position.x).roundToInt().coerceIn(0, lastIdx)
                        var index = startIndex
                        var dragging = false
                        val startX = down.position.x

                        glowAt = down.position
                        if (!smooth) {
                            scope.launch { swell.animateTo(1f, pressSpring) }
                            scope.launch { lift.animateTo(1f, liftSpring) }
                        }
                        if (rich) {
                            scope.launch { glow.animateTo(1f, tween(90)) }
                        }
                        // 点按：透镜先滑到手指下的格子（与 FlClash 的 travelSpring 一致）
                        scope.launch { lens.animateTo(startIndex.toFloat(), travel) }

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = change.position.x
                            if (!dragging && abs(dx - startX) > slop) dragging = true
                            if (dragging) {
                                change.consume()
                                val pos = positionAt(dx)
                                scope.launch { lens.snapTo(pos) }
                                glowAt = change.position
                                val next = positionAt(dx).roundToInt().coerceIn(0, lastIdx)
                                if (next != index) {
                                    index = next
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (!smooth) {
                                    // 越过两端时整条被"拉长"一点，松手弹回
                                    val over = dx - dx.coerceIn(0f, size.width.toFloat())
                                    val limit = size.height * 0.22f
                                    val pull = rubberBand(over, limit) / (cellPx * 1.2f)
                                    scope.launch { stretch.animateTo(pull.coerceIn(-0.12f, 0.12f), pressSpring) }
                                }
                            }
                        }

                        val target = if (dragging) index else startIndex
                        if (!smooth) {
                            scope.launch { swell.animateTo(0f, pressSpring) }
                            // 短按也要把抬升走满再落回，否则手指一闪而过只剩"抖一下"
                            scope.launch {
                                lift.animateTo(1f, liftSpring)
                                lift.animateTo(0f, liftSpring)
                            }
                            scope.launch { stretch.animateTo(0f, pressSpring) }
                        }
                        if (rich) {
                            scope.launch { glow.animateTo(0f, tween(520)) }
                        }
                        if (target != selectedIndex) {
                            onSelect(target)
                        } else {
                            // 拖回原格：LaunchedEffect 不会触发，手动收回
                            scope.launch { lens.animateTo(target.toFloat(), travel) }
                        }
                    }
                }
        ) {
            // ① 玻璃底：单独一层，这样外层的透镜可以溢出到条外（iOS 抬升时就是溢出的）
            Box(
                Modifier
                    .matchParentSize()
                    .liquidGlass(RoundedCornerShape(50), elevation = 12.dp, cornerRadiusPx = 31f)
            )

            // ② 选中透镜：画在玻璃之上、内容之下；不受玻璃裁剪，抬升时可以鼓出来
            val platterTop = if (dark) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.86f)
            val platterBottom = if (dark) Color.White.copy(alpha = 0.17f) else Color.White.copy(alpha = 0.64f)
            val rim = if (dark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.85f)
            val glowColor = scheme.primary
            Canvas(Modifier.matchParentSize()) {
                val padPx = BAR_PAD.dp.toPx()
                val cellPx = (size.width - padPx * 2) / items.size
                val lensBaseW = cellPx + LENS_OVERHANG.dp.toPx()
                val liftV = lift.value.coerceIn(0f, 1.2f)
                val grow = LENS_GROW.dp.toPx() * 2f * liftV
                val j = jelly.floatValue
                val st = stretch.value
                val w = (lensBaseW + grow) * (1f + j) * (1f + st)
                val h = (size.height - padPx * 2 + grow) * (1f - j * 1.4f) * (1f - st * 1.4f)
                val centerX = padPx + cellPx * lens.value + lensBaseW / 2f
                val left = centerX - w / 2f
                val top = size.height / 2f - h / 2f
                val corner = CornerRadius(h / 2f, h / 2f)

                // 指尖光晕：裁剪在药丸内，不糊到条外
                if (rich && glow.value > 0.01f) {
                    val g = glow.value
                    val pill = Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                0f, 0f, size.width, size.height, CornerRadius(size.height / 2f)
                            )
                        )
                    }
                    clipPath(pill) {
                        val reach = 26.dp.toPx() * (1f + 2.6f * (1f - g))
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(glowColor.copy(alpha = 0.18f * g * g), Color.Transparent),
                                center = glowAt,
                                radius = reach
                            ),
                            radius = reach,
                            center = glowAt
                        )
                    }
                }

                // 玻璃内胆：静止时是一块接近实心的浅色"托"，抬起来时化开成清玻璃
                val fade = 1f - 0.9f * liftV
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            platterTop.copy(alpha = platterTop.alpha * fade),
                            platterBottom.copy(alpha = platterBottom.alpha * fade)
                        )
                    ),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = corner
                )
                // 顶部高光 + 底部内阴影：给出玻璃厚度
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = rim.alpha * (0.5f + 0.5f * liftV) * fade),
                        0.35f to Color.Transparent,
                        1f to Color(0xFF0A1220).copy(alpha = if (dark) 0.22f else 0.06f)
                    ),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = corner
                )
                // 抬起后补一圈折射边，像被指尖"拎"起来的玻璃片
                if (liftV > 0.01f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.34f * liftV),
                        topLeft = Offset(left + 0.5f, top + 0.5f),
                        size = Size(w - 1f, h - 1f),
                        cornerRadius = corner,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                // 常驻细边，透镜在浅色背景上也有轮廓
                drawRoundRect(
                    color = rim.copy(alpha = rim.alpha * 0.55f * (1f - liftV) + 0.2f * liftV),
                    topLeft = Offset(left + 0.5f, top + 0.5f),
                    size = Size(w - 1f, h - 1f),
                    cornerRadius = corner,
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }

            // ③ 图标 + 文字
            Row(Modifier.fillMaxSize().padding(horizontal = BAR_PAD.dp)) {
                items.forEachIndexed { i, item ->
                    val active = i == selectedIndex
                    val tint by animateColorAsState(
                        targetValue = if (active) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.92f),
                        animationSpec = tween(if (smooth) 120 else 220),
                        label = "dockTint$i"
                    )
                    Box(
                        Modifier
                            .width(cellW)
                            .fillMaxHeight()
                            // 手势走的是自定义 pointerInput，读屏需要单独补一份 Tab 语义
                            .semantics {
                                role = Role.Tab
                                this.selected = active
                                contentDescription = item.label
                                onClick(label = item.label) {
                                    onSelect(i)
                                    true
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.graphicsLayer {
                                // 透镜抬起时，被它罩住的内容跟着放大（读在图层里，不触发重组）
                                val s = if (smooth || !active) 1f else 1f + 0.16f * lift.value
                                scaleX = s
                                scaleY = s
                            }
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(ICON_SIZE.dp)
                            )
                            Spacer(Modifier.height(CONTENT_GAP.dp))
                            Text(
                                text = item.label,
                                color = tint,
                                fontSize = LABEL_SIZE.sp,
                                lineHeight = LABEL_LEADING.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 越界阻尼：越拉越沉，但永远拉不穿 */
private fun rubberBand(overshoot: Float, limit: Float): Float {
    if (overshoot == 0f || limit <= 0f) return 0f
    val pull = 1f - 1f / (abs(overshoot) * 0.55f / limit + 1f)
    return limit * pull * sign(overshoot)
}

private fun saturate(v: Float): Float = 1f - 2f / (kotlin.math.exp(2f * v) + 1f)
