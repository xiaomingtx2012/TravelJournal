package cn.traveljournal.app.ui.ticket

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.data.shouldTear
import cn.traveljournal.app.data.stationCode
import cn.traveljournal.app.data.tearProgress
import cn.traveljournal.app.ui.IOSBlue
import cn.traveljournal.app.ui.IOSGreen
import cn.traveljournal.app.ui.glass.GlassButton
import cn.traveljournal.app.ui.glass.GlassCard
import cn.traveljournal.app.ui.glass.GlassIconButton
import cn.traveljournal.app.ui.glass.LocalGlassLevel
import cn.traveljournal.app.ui.glass.SquircleShape
import cn.traveljournal.app.ui.glass.liquidGlass
import cn.traveljournal.app.ui.i18n.LocalStrings
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class TearPhase { Ready, Tearing, Done }

/**
 * 检票面板：把一张还没出发的行程做成登机牌，向右拖右侧副票就能撕下来，
 * 正票会缩小掉进底部的集票箱。
 *
 * 位移是一个 px 级的状态值：手势跟手改它，松手后的回弹、甩飞用动画改它，
 * 同一时刻只有一个来源在写，所以「拖到一半松手」不会出现回弹和手指打架的跳帧。
 */
@Composable
fun TicketTearSheet(
    trip: TripEntity,
    boxCount: Int,
    onDismiss: () -> Unit,
    onTorn: () -> Unit,
    onOpenBox: () -> Unit
) = TicketTearPane(trip, boxCount, onDismiss, onTorn, onOpenBox, inDialog = true)

/**
 * 面板本体。拆出来是为了截图测试能直接画它——Dialog 是独立窗口，
 * 截图引擎抓不到，测试里得把内容当普通 Composable 渲染。
 */
@Composable
internal fun TicketTearPane(
    trip: TripEntity,
    boxCount: Int,
    onDismiss: () -> Unit,
    onTorn: () -> Unit,
    onOpenBox: () -> Unit,
    inDialog: Boolean = true,
    previewDone: Boolean = false
) {
    val s = LocalStrings.current
    val dark = isSystemInDarkTheme()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val accent = if (trip.type == "flight") IOSBlue else IOSGreen
    val ink = MaterialTheme.colorScheme.onSurface

    var phase by remember { mutableStateOf(if (previewDone) TearPhase.Done else TearPhase.Ready) }
    // 用普通状态而不是 Animatable：手势作用域是受限协程，只能读写信箱，
    // 回弹动画统一交给外部 scope，拖动时取消即可，不会和手指打架
    var offsetPx by remember { mutableFloatStateOf(0f) }
    var drop by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    val scope = rememberCoroutineScope()
    val stubWidth = 96.dp
    val stubPx = with(density) { stubWidth.toPx() }
    val tear = (offsetPx / stubPx).coerceIn(0f, 1f)
    val stubAlpha = (1f - ((tear - 0.72f) / 0.28f)).coerceIn(0f, 1f)

    // 落点：正票要飞到集票箱的高度，位置靠实测量，不写死 dp
    var ticketCenterY by remember { mutableFloatStateOf(0f) }
    var boxMouthY by remember { mutableFloatStateOf(0f) }
    var ticketWidthPx by remember { mutableFloatStateOf(0f) }
    val dropDistance = if (ticketCenterY > 0f && boxMouthY > 0f) {
        (boxMouthY - ticketCenterY).coerceAtLeast(120f)
    } else 420f

    suspend fun flyBack() {
        animate(offsetPx, 0f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f)) { v, _ ->
            offsetPx = v
        }
    }

    suspend fun tearApart() {
        phase = TearPhase.Tearing
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        // 先把状态落库：就算中途退出，票也不会白撕
        onTorn()
        coroutineScope {
            launch {
                animate(
                    offsetPx, stubPx * 3.6f,
                    animationSpec = tween(durationMillis = 440, easing = FastOutLinearInEasing)
                ) { v, _ -> offsetPx = v }
            }
            launch {
                animate(0f, 1f, animationSpec = tween(520, easing = FastOutSlowInEasing)) { v, _ ->
                    drop = v
                }
            }
        }
        offsetPx = stubPx * 3.6f
        drop = 1f
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        phase = TearPhase.Done
    }

    val body: @Composable () -> Unit = {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    if (dark) Color(0xFF04070D).copy(alpha = 0.62f)
                    else Color(0xFF0B1626).copy(alpha = 0.3f)
                )
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                /* 顶栏 */
                Row(
                    Modifier.fillMaxWidth().height(54.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        Icons.Default.Close, s.cancel, size = 38.dp,
                        tintColor = ink.copy(alpha = 0.75f)
                    ) { onDismiss() }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .liquidGlass(RoundedCornerShape(50), elevation = 8.dp, cornerRadiusPx = 20f)
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TicketGlyph(accent, Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${s.ticketBoxTitle} $boxCount",
                                fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                                color = ink.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                Text(
                    if (trip.type == "flight") "CHECK-IN · BOARDING PASS" else "CHECK-IN · RAIL TICKET",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.2.sp,
                    color = ink.copy(alpha = 0.46f)
                )

                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (phase != TearPhase.Done) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { c ->
                                        ticketWidthPx = c.size.width.toFloat()
                                        ticketCenterY = c.positionInRoot().y + c.size.height / 2f
                                    }
                                    .pointerInput(stubPx, phase) {
                                        if (phase != TearPhase.Ready) return@pointerInput
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            // 只有按在副票上才开始撕，按票面别处不做任何事
                                            // 手不必精确按在副票上：撕线往左 40dp 也算，
                                            // 但从票面中间开始横划不会误撕
                                            val startX = ticketWidthPx - stubPx - 40.dp.toPx()
                                            if (down.position.x < startX) return@awaitEachGesture
                                            settleJob?.cancel()

                                            val tracker = VelocityTracker()
                                            tracker.addPosition(down.uptimeMillis, down.position)
                                            var lastX = down.position.x
                                            var total = 0f
                                            var buzzed = false

                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val ch = event.changes.firstOrNull { it.id == down.id }
                                                    ?: break
                                                if (!ch.pressed) break
                                                tracker.addPosition(ch.uptimeMillis, ch.position)
                                                val dx = ch.position.x - lastX
                                                lastX = ch.position.x
                                                total = (total + dx).coerceAtLeast(0f)

                                                // 越过 1.15 倍后加阻尼，像拉一根有弹性的纸
                                                val soft = stubPx * 1.15f
                                                val visual = if (total > soft) soft + (total - soft) * 0.28f
                                                else total
                                                offsetPx = visual

                                                if (!buzzed && abs(total) > 14f) {
                                                    buzzed = true
                                                    haptics.performHapticFeedback(
                                                        HapticFeedbackType.TextHandleMove
                                                    )
                                                }
                                                ch.consume()
                                            }

                                            val vx = tracker.calculateVelocity().x
                                            val tearIt = shouldTear(total, stubPx, vx)
                                            settleJob = scope.launch {
                                                if (tearIt) tearApart() else flyBack()
                                            }
                                        }
                                    }
                                    .graphicsLayer {
                                        val d = drop
                                        scaleX = 1f - 0.56f * d
                                        scaleY = 1f - 0.56f * d
                                        translationY = dropDistance * d
                                        rotationZ = d * 7f
                                        alpha = 1f - 0.9f * d
                                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    }
                            ) {
                                BoardingPass(
                                    trip = trip,
                                    stubOffsetPx = offsetPx,
                                    stubRotation = tear * 8f,
                                    stubAlpha = stubAlpha,
                                    tear = tear,
                                    stubWidth = stubWidth
                                )
                            }

                            Spacer(Modifier.height(22.dp))
                            TearHint(tear = tear, accent = accent, ready = phase == TearPhase.Ready)
                            Spacer(Modifier.height(20.dp))
                            DropGuide(accent)
                        }
                    } else {
                        TornPanel(
                            route = "${stationCode(trip.fromName)} → ${stationCode(trip.toName)}",
                            accent = accent,
                            onOpenBox = onOpenBox,
                            onDone = onDismiss
                        )
                    }
                }

                /* 集票箱：撕票动画的落点 */
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TicketBoxArt(
                        accent = accent,
                        count = boxCount + if (phase == TearPhase.Done) 1 else 0,
                        lift = drop,
                        modifier = Modifier
                            .width(158.dp)
                            .height(100.dp)
                            .onGloballyPositioned { c ->
                                boxMouthY = c.positionInRoot().y + c.size.height * 0.34f
                            }
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        s.ticketBoxTitle,
                        fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium,
                        color = ink.copy(alpha = 0.38f)
                    )
                }
                Spacer(Modifier.height(56.dp))
            }
        }
    }

    if (inDialog) {
        Dialog(
            onDismissRequest = { if (phase == TearPhase.Ready) onDismiss() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = phase != TearPhase.Tearing,
                dismissOnClickOutside = phase == TearPhase.Ready
            )
        ) { body() }
    } else {
        body()
    }
}

/* ---------------- 撕票进度提示 ---------------- */

@Composable
private fun TearHint(tear: Float, accent: Color, ready: Boolean) {
    val s = LocalStrings.current
    val ink = MaterialTheme.colorScheme.onSurface
    val level = LocalGlassLevel.current

    val pulse = if (ready && level != GlassLevel.SMOOTH) {
        val t = rememberInfiniteTransition(label = "hint")
        t.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse
            ),
            label = "hintX"
        )
    } else null

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .width(136.dp).height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(ink.copy(alpha = 0.1f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((tear / 0.55f).coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(accent.copy(0.6f), accent)))
            )
        }
        Spacer(Modifier.height(11.dp))
        Row(
            modifier = Modifier.widthIn(max = 300.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "→", fontSize = 13.sp, color = accent.copy(alpha = 0.85f),
                modifier = if (pulse != null) Modifier.graphicsLayer {
                    translationX = pulse.value * 5.dp.toPx()
                    alpha = 0.55f + pulse.value * 0.45f
                } else Modifier
            )
            Spacer(Modifier.width(7.dp))
            Text(
                when {
                    tear >= 0.55f -> s.tearHintRelease
                    tear > 0.02f -> s.tearHintMore
                    else -> s.tearHint
                },
                fontSize = 11.5.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
                color = ink.copy(alpha = 0.5f)
            )
        }
    }
}

/** 票到箱子的那一段路：几个逐渐变淡的圆点，把视线从票引到箱口 */
@Composable
private fun DropGuide(accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        repeat(8) { i ->
            Box(
                Modifier
                    .size(2.8.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.36f - i * 0.038f))
            )
            if (i < 7) Spacer(Modifier.height(12.dp))
        }
    }
}

/* ---------------- 撕完后的落定面板 ---------------- */

@Composable
private fun TornPanel(
    route: String,
    accent: Color,
    onOpenBox: () -> Unit,
    onDone: () -> Unit
) {
    val s = LocalStrings.current
    GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(30.dp), elevation = 24.dp) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.72f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                s.tornTitle, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(7.dp))
            Text(
                s.tornBody(route), fontSize = 12.5.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 3, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(s.openTicketBox, onClick = onOpenBox, accent = true)
                GlassButton(s.doneWord, onClick = onDone)
            }
        }
    }
}
