package cn.traveljournal.app.ui.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.data.stationCode
import cn.traveljournal.app.data.ticketNo
import cn.traveljournal.app.data.ticketTilt
import cn.traveljournal.app.ui.IOSBlue
import cn.traveljournal.app.ui.IOSGreen
import cn.traveljournal.app.ui.glass.LocalGlassLevel
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.ui.i18n.LocalStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 集票箱：撕下来的正票都躺在这里。
 *
 * 每张票都保留撕口（右侧锯齿），按 id 稳定倾斜一点点，像贴在本子上的票根；
 * 点开可以看详情、重新取回。
 */
@Composable
fun TicketBoxView(
    trips: List<TripEntity>,
    onOpen: (TripEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = IOSBlue

    if (trips.isEmpty()) {
        Column(
            modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TicketBoxArt(accent, Modifier.width(150.dp).height(96.dp), count = 0)
            Spacer(Modifier.height(16.dp))
            Text(
                s.ticketBoxEmptyTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp, color = ink
            )
            Spacer(Modifier.height(7.dp))
            Text(
                s.ticketBoxEmptyBody, fontSize = 12.5.sp, lineHeight = 19.sp,
                textAlign = TextAlign.Center, color = ink.copy(alpha = 0.5f)
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 190.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TicketBoxArt(accent, Modifier.width(86.dp).height(56.dp), count = trips.size)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        s.ticketBoxTitle, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp, color = ink
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        s.ticketBoxSubtitle(trips.size), fontSize = 11.sp, lineHeight = 15.sp,
                        color = ink.copy(alpha = 0.48f)
                    )
                }
            }
        }
        items(trips, key = { it.id }) { trip ->
            TicketStubCard(trip = trip, onClick = { onOpen(trip) })
        }
    }
}

@Composable
private fun TicketStubCard(trip: TripEntity, onClick: () -> Unit) {
    val s = LocalStrings.current
    val paper = rememberTicketColors()
    val accent = if (trip.type == "flight") IOSBlue else IOSGreen
    val level = LocalGlassLevel.current
    val shape = remember { TicketPieceShape(16.dp, TearSide.Right, 11, 4.5.dp) }
    val tilt = remember(trip.id) { ticketTilt(trip.id) }
    val tornDay = remember(trip.tornAt) {
        runCatching { SimpleDateFormat("MM-dd", Locale.US).format(Date(trip.tornAt)) }
            .getOrDefault("")
    }

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.88f)
            .graphicsLayer {
                rotationZ = if (level == GlassLevel.SMOOTH) 0f else tilt
            }
            .shadow(9.dp, RoundedCornerShape(16.dp), clip = false)
            .clip(shape)
            .ticketPaper(paper, accent)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.fillMaxSize().padding(13.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "#${ticketNo(trip.id)}", fontSize = 7.5.sp, fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.4.sp, color = paper.ink.copy(alpha = 0.34f)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    s.tornAtLabel(tornDay), fontSize = 7.5.sp, fontFamily = FontFamily.Monospace,
                    color = paper.ink.copy(alpha = 0.34f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                stationCode(trip.fromName), fontSize = 23.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp, lineHeight = 25.sp, color = paper.ink
            )
            Box(
                Modifier.padding(vertical = 5.dp)
                    .width(1.dp).height(11.dp)
                    .background(accent.copy(alpha = 0.3f))
            )
            Text(
                stationCode(trip.toName), fontSize = 23.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp, lineHeight = 25.sp, color = paper.ink
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.fillMaxWidth().height(1.dp)
                    .background(paper.ink.copy(alpha = 0.14f))
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "${trip.date.takeLast(5)} · ${trip.number.ifBlank { trip.date.takeLast(2) }}",
                fontSize = 8.5.sp, fontFamily = FontFamily.Monospace,
                color = paper.ink.copy(alpha = 0.5f)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${trip.fromName} → ${trip.toName}",
                fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = paper.ink.copy(alpha = 0.38f)
            )
        }
        // 撕口一侧压一条淡淡的影，纸看起来是被扯开的
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .width(8.dp)
                .fillMaxHeight()
                .background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(
                            androidx.compose.ui.graphics.Color.Transparent,
                            paper.ink.copy(alpha = 0.06f)
                        )
                    )
                )
        )
    }
}
