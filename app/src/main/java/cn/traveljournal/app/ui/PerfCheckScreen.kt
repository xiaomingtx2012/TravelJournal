package cn.traveljournal.app.ui

import android.view.Choreographer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.DeviceProbe
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.data.PerfProfile
import cn.traveljournal.app.ui.glass.*
import cn.traveljournal.app.ui.i18n.LocalStrings
import kotlin.math.cos
import kotlin.math.sin

/**
 * 首次运行（或升级后的第一次运行）的性能自检。
 *
 * 直接跑一段真实负载的动画，用 Choreographer 采帧，比看 CPU 型号更靠谱：
 * 同型号机器在散热差、后台多的时候表现完全不同。
 *
 * 测完给推荐档位，用户可以改。改完立刻生效，不需要重启。
 */
@Composable
fun PerfCheckScreen(
    onDone: (GlassLevel) -> Unit,
    onSkip: () -> Unit
) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    val device = remember { PerfProfile.probeDevice(ctx) }

    var phase by remember { mutableStateOf(Phase.Intro) }
    var fps by remember { mutableIntStateOf(0) }
    var p95 by remember { mutableIntStateOf(0) }
    var jank by remember { mutableFloatStateOf(0f) }
    var picked by remember { mutableStateOf(GlassLevel.BALANCED) }

    // 测试中按返回不做任何事；出结果后按返回等同确认，避免误退把选择丢掉
    BackHandler {
        if (phase == Phase.Done) onDone(picked)
    }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f))) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                s.perfTitle,
                fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                s.perfSubtitle,
                fontSize = 13.sp, lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(Modifier.height(18.dp))

            /* ---------- 测试舞台 ---------- */
            GlassCard(Modifier.fillMaxWidth().height(230.dp), shape = SquircleShape(26.dp), elevation = 18.dp) {
                LoadStage(running = phase == Phase.Running)
                if (phase != Phase.Done) {
                    Column(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (phase == Phase.Running) s.perfRunning else s.perfReady,
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                        )
                        if (phase == Phase.Running) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                s.perfRunningHint,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            when (phase) {
                Phase.Intro -> {
                    Text(
                        s.perfIntroBody,
                        fontSize = 12.5.sp, lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            s.perfDeviceLabel + " · " + device.summary,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassButton(
                        s.perfStart, onClick = { phase = Phase.Running },
                        modifier = Modifier.fillMaxWidth(), accent = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            s.perfSkip,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSkip() }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                Phase.Running -> Unit

                Phase.Done -> {
                    // 结果
                    GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(22.dp), elevation = 10.dp) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        "$fps",
                                        fontSize = 40.sp, fontWeight = FontWeight.Bold,
                                        letterSpacing = (-1.5).sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        " fps", fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                                Text(
                                    s.perfStats(p95, (jank * 100).toInt()),
                                    fontSize = 12.sp, lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    s.perfDeviceLabel, fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    device.summary, fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        s.perfChoose,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                    Spacer(Modifier.height(10.dp))

                    val recommended = PerfProfile.recommend(fps, p95, device)
                    LevelOption(
                        level = GlassLevel.RICH,
                        title = s.perfRich,
                        desc = s.perfRichDesc,
                        recommended = recommended == GlassLevel.RICH,
                        selected = picked == GlassLevel.RICH,
                        badge = s.perfRecommended
                    ) { picked = GlassLevel.RICH }
                    Spacer(Modifier.height(8.dp))
                    LevelOption(
                        level = GlassLevel.BALANCED,
                        title = s.perfBalanced,
                        desc = s.perfBalancedDesc,
                        recommended = recommended == GlassLevel.BALANCED,
                        selected = picked == GlassLevel.BALANCED,
                        badge = s.perfRecommended
                    ) { picked = GlassLevel.BALANCED }
                    Spacer(Modifier.height(8.dp))
                    LevelOption(
                        level = GlassLevel.SMOOTH,
                        title = s.perfSmooth,
                        desc = s.perfSmoothDesc,
                        recommended = recommended == GlassLevel.SMOOTH,
                        selected = picked == GlassLevel.SMOOTH,
                        badge = s.perfRecommended
                    ) { picked = GlassLevel.SMOOTH }

                    Spacer(Modifier.height(18.dp))
                    GlassButton(
                        s.perfConfirm, onClick = { onDone(picked) },
                        modifier = Modifier.fillMaxWidth(), accent = true
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            s.perfChangeLater,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }

        // 运行中才采样，避免页面停留时也算进成绩
        if (phase == Phase.Running) {
            FrameProbe(
                onFinish = { f, p, j ->
                    fps = f; p95 = p; jank = j
                    PerfProfile.setLastFps(ctx, f)
                    phase = Phase.Done
                    // 默认选中推荐项
                    picked = PerfProfile.recommend(f, p, device)
                }
            )
        }
    }
}

private enum class Phase { Intro, Running, Done }

/**
 * 帧采样：Choreographer 每帧回调一次，用相邻帧时间差算实际刷新节奏。
 * 同时界面上的 [LoadStage] 在跑动画，所以采到的是"有真实负载时"的帧率。
 */
@Composable
private fun FrameProbe(onFinish: (fps: Int, p95: Int, jank: Float) -> Unit) {
    DisposableEffect(Unit) {
        val ch = Choreographer.getInstance()
        var alive = true
        var first = 0L
        var last = 0L
        val spans = ArrayList<Long>(256)

        val cb = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!alive) return
                if (first == 0L) first = frameTimeNanos
                if (last != 0L) spans.add((frameTimeNanos - last) / 1_000_000L)
                last = frameTimeNanos
                val elapsedMs = (frameTimeNanos - first) / 1_000_000L
                if (elapsedMs < 2400L) {
                    ch.postFrameCallback(this)
                    return
                }
                // 丢掉前 6 帧：进入动画、首帧布局不属于稳态
                val v = spans.drop(6).filter { it in 1..200 }.sorted()
                if (v.isEmpty()) {
                    onFinish(60, 16, 0f)
                    return
                }
                val frames = v.size.toFloat()
                val fps = (1000f / v.average().toFloat()).coerceIn(5f, 144f)
                val p95 = v[((v.size - 1) * 0.95f).toInt()]
                val median = v[v.size / 2].toFloat()
                val threshold = (median * 1.6f).coerceAtLeast(median + 6f)
                val jank = v.count { it > threshold } / frames
                onFinish(fps.toInt(), p95.toInt(), jank)
            }
        }
        ch.postFrameCallback(cb)
        onDispose { alive = false }
    }
}

/**
 * 视觉负载：6 块玻璃在轨道上移动，各自带一条随帧移动的高光。
 * 高光会让玻璃的绘制指令每帧失效、真正重绘 —— 这正是转场时掉帧的那部分开销。
 */
@Composable
private fun LoadStage(running: Boolean) {
    val transition = rememberInfiniteTransition(label = "load")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "t"
    )
    // 只有真正在测的时候才读 t：否则每秒 60 次的动画值会让整块舞台持续重组
    val p = if (running) t else 0.35f

    BoxWithConstraints(Modifier.fillMaxSize().padding(14.dp)) {
        val w = maxWidth
        val h = maxHeight
        val primary = MaterialTheme.colorScheme.primary
        repeat(6) { i ->
            val ang = (p * 2f * Math.PI + i * Math.PI / 3.0).toFloat()
            val dx = w * 0.34f * sin(ang)
            val dy = h * 0.20f * cos(ang * 1.4f) - h * 0.07f
            val boxSize = 58.dp
            Box(
                Modifier
                    .offset(
                        x = (w - boxSize) / 2 + dx,
                        y = (h - boxSize) / 2 + dy
                    )
                    .size(boxSize)
                    .liquidGlass(SquircleShape(17.dp), elevation = if (running) 9.dp else 6.dp, cornerRadiusPx = 17f)
                    .graphicsLayer {
                        rotationZ = sin(ang) * 8f
                        scaleX = 0.9f + 0.18f * cos(ang)
                        scaleY = scaleX
                    }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    // 每帧变化的高光位置：保证玻璃的 draw lambda 无法被复用
                    val d = this.size.minDimension
                    val gx = d * (0.5f + 0.45f * sin(ang + 1f))
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                            center = Offset(gx, d * 0.3f),
                            radius = d * 0.7f
                        ),
                        radius = d * 0.7f,
                        center = Offset(gx, d * 0.3f)
                    )
                    drawCircle(
                        primary.copy(alpha = 0.16f),
                        radius = d * 0.2f,
                        center = Offset(d * 0.5f, d * 0.62f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelOption(
    level: GlassLevel,
    title: String,
    desc: String,
    recommended: Boolean,
    selected: Boolean,
    badge: String,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) primary.copy(alpha = 0.13f) else textColor.copy(alpha = 0.035f))
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) primary.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                    color = if (selected) primary else textColor.copy(alpha = 0.9f)
                )
                if (recommended) {
                    Spacer(Modifier.width(7.dp))
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.16f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(badge, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = primary)
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(desc, fontSize = 11.5.sp, lineHeight = 17.sp, color = textColor.copy(alpha = 0.5f))
        }
        if (selected) {
            Icon(Icons.Default.Check, null, tint = primary, modifier = Modifier.size(19.dp))
        }
    }
}
