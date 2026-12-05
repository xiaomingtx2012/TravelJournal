package cn.traveljournal.app.ui.ticket

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.barcodeBits
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.data.stationCode
import cn.traveljournal.app.data.ticketNo
import cn.traveljournal.app.ui.IOSBlue
import cn.traveljournal.app.ui.IOSGreen
import cn.traveljournal.app.ui.i18n.LocalStrings

/**
 * 一张可以撕的登机牌 / 车票。
 *
 * 左边正票、右边副票，中间是一条齿孔撕线。副票的位移与旋转由外部驱动
 * （撕票面板要拿它做甩飞动画），这里只负责画。
 */
@Composable
fun BoardingPass(
    trip: TripEntity,
    modifier: Modifier = Modifier,
    stubOffsetPx: Float = 0f,
    stubRotation: Float = 0f,
    stubAlpha: Float = 1f,
    tear: Float = 0f,
    stubWidth: Dp = 96.dp,
    height: Dp = 228.dp
) {
    val paper = rememberTicketColors()
    val accent = if (trip.type == "flight") IOSBlue else IOSGreen
    val flight = trip.type == "flight"

    // 齿高随撕开程度长出来；不撕的时候是 0，两片拼起来就是一张完整的卡
    val amplitude = (9f * tear.coerceIn(0f, 1f)).dp
    val mainShape = TicketPieceShape(22.dp, TearSide.Right, 13, amplitude)
    val stubShape = TicketPieceShape(22.dp, TearSide.Left, 13, amplitude)
    val perfAlpha = (1f - tear * 1.6f).coerceIn(0f, 1f) * 0.55f

    Row(modifier.height(height)) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .shadow(
                    12.dp, RoundedCornerShape(22.dp), clip = false,
                    ambientColor = Color(0xFF14223A).copy(alpha = 0.16f),
                    spotColor = Color(0xFF14223A).copy(alpha = 0.2f)
                )
                .clip(mainShape)
                .ticketPaper(paper, accent)
                .perforation(TearSide.Right, paper.ink, perfAlpha)
                .padding(start = 16.dp, end = 14.dp, top = 13.dp, bottom = 12.dp)
        ) {
            // 票头
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(27.dp).clip(RoundedCornerShape(9.dp))
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (flight) "✈" else "🚄", fontSize = 13.sp, color = Color.White
                    )
                }
                Spacer(Modifier.width(9.dp))
                val head = if (flight) "BOARDING PASS" else "RAIL TICKET"
                val sub = LocalStrings.current.let {
                    if (flight) it.passLabelFlight else it.passLabelTrain
                }
                Column {
                    Text(
                        head,
                        fontSize = 8.5.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp, color = paper.ink.copy(alpha = 0.42f)
                    )
                    // 英文界面下这行会和上一行重样，中文才补一个中文名
                    if (!sub.equals(head, ignoreCase = true)) {
                        Text(
                            sub,
                            fontSize = 10.5.sp, fontWeight = FontWeight.Medium,
                            color = paper.ink.copy(alpha = 0.72f)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "NO.",
                        fontSize = 7.sp, letterSpacing = 1.4.sp,
                        color = paper.ink.copy(alpha = 0.3f)
                    )
                    Text(
                        ticketNo(trip.id), fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp,
                        color = paper.ink.copy(alpha = 0.62f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 三字码对
            Row(verticalAlignment = Alignment.Bottom) {
                Column {
                    Text(
                        stationCode(trip.fromName),
                        fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                        lineHeight = 29.sp, color = paper.ink
                    )
                    Text(
                        trip.fromName,
                        fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = paper.ink.copy(alpha = 0.52f)
                    )
                }
                Box(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 0.dp)) {
                    RouteConnector(accent, paper.ink.copy(alpha = 0.3f), Modifier.fillMaxWidth())
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        stationCode(trip.toName),
                        fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                        lineHeight = 29.sp, color = paper.ink
                    )
                    Text(
                        trip.toName,
                        fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = paper.ink.copy(alpha = 0.52f)
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            DashRule(paper.ink.copy(alpha = 0.16f))
            Spacer(Modifier.height(9.dp))

            Row {
                Field(
                    "DATE",
                    trip.date.takeLast(5), paper.ink, Modifier.weight(1f)
                )
                Field(
                    if (flight) "FLIGHT" else "TRAIN",
                    trip.number.ifBlank { "—" }, paper.ink, Modifier.weight(1f)
                )
                Field(
                    "TIME",
                    trip.departTime.ifBlank { "—" }, paper.ink, Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))
            Barcode(
                bits = barcodeBits(trip.id, 64),
                color = paper.ink.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth(),
                height = 22.dp
            )
        }

        // 副票：撕的就是它
        Column(
            Modifier
                .width(stubWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = stubOffsetPx
                    rotationZ = stubRotation
                    rotationY = -stubRotation * 0.5f
                    cameraDistance = 24f * density
                    alpha = stubAlpha
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                // 投影必须在 graphicsLayer 里面，否则副票转了、影子还留在原地
                .shadow(
                    8.dp, RoundedCornerShape(22.dp), clip = false,
                    ambientColor = Color(0xFF14223A).copy(alpha = 0.14f),
                    spotColor = Color(0xFF14223A).copy(alpha = 0.18f)
                )
                .clip(stubShape)
                .ticketPaper(paper, accent)
                .perforation(TearSide.Left, paper.ink, perfAlpha)
                .padding(horizontal = 9.dp, vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                LocalStrings.current.stubLabel,
                fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp,
                color = paper.ink.copy(alpha = 0.55f)
            )
            if (LocalStrings.current.stubLabel.uppercase() != "STUB") {
                Text(
                    "STUB",
                    fontSize = 6.5.sp, letterSpacing = 1.6.sp,
                    color = paper.ink.copy(alpha = 0.3f)
                )
            }
            Spacer(Modifier.height(11.dp))
            Barcode(
                bits = barcodeBits(trip.id + "s", 26),
                color = paper.ink.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
                height = 40.dp
            )
            Spacer(Modifier.weight(1f))
            Text(
                stationCode(trip.fromName),
                fontSize = 12.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
                color = paper.ink.copy(alpha = 0.9f)
            )
            Box(
                Modifier.padding(vertical = 3.dp)
                    .width(1.dp).height(9.dp)
                    .background(paper.ink.copy(alpha = 0.22f))
            )
            Text(
                stationCode(trip.toName),
                fontSize = 12.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
                color = paper.ink.copy(alpha = 0.9f)
            )
            Spacer(Modifier.weight(1f))
            Text(
                trip.date.takeLast(5),
                fontSize = 8.sp, fontFamily = FontFamily.Monospace,
                color = paper.ink.copy(alpha = 0.42f)
            )
        }
    }
}

@Composable
private fun Field(label: String, value: String, ink: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            label, fontSize = 6.8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
            color = ink.copy(alpha = 0.34f)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace, letterSpacing = 0.2.sp,
            color = ink.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

/** 虚线分隔 */
@Composable
private fun DashRule(color: Color) {
    Canvas(Modifier.fillMaxWidth().height(1.dp)) {
        val dash = 3.dp.toPx()
        val gap = 3.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(color, androidx.compose.ui.geometry.Offset(x, 0f),
                androidx.compose.ui.geometry.Offset((x + dash).coerceAtMost(size.width), 0f),
                1.dp.toPx())
            x += dash + gap
        }
    }
}

/** 两地之间：一条虚线，末端一个小箭头，飞的和坐的都适用 */
@Composable
private fun RouteConnector(accent: Color, line: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.height(16.dp)) {
        val y = size.height / 2f
        val end = size.width - 7.dp.toPx()
        val dash = 2.6.dp.toPx()
        val gap = 3.dp.toPx()
        var x = 2.dp.toPx()
        while (x < end) {
            drawLine(line, androidx.compose.ui.geometry.Offset(x, y),
                androidx.compose.ui.geometry.Offset((x + dash).coerceAtMost(end), y),
                1.2.dp.toPx())
            x += dash + gap
        }
        // 箭头
        val a = 3.4.dp.toPx()
        drawLine(accent, androidx.compose.ui.geometry.Offset(end + 1.dp.toPx(), y - a),
            androidx.compose.ui.geometry.Offset(end + 4.dp.toPx(), y), 1.6.dp.toPx())
        drawLine(accent, androidx.compose.ui.geometry.Offset(end + 1.dp.toPx(), y + a),
            androidx.compose.ui.geometry.Offset(end + 4.dp.toPx(), y), 1.6.dp.toPx())
        // 起点圆点
        drawCircle(accent.copy(alpha = 0.8f), 1.6.dp.toPx(), androidx.compose.ui.geometry.Offset(1.5.dp.toPx(), y))
    }
}
