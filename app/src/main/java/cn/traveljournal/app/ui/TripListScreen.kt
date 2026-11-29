package cn.traveljournal.app.ui

import android.widget.Toast
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.TripRepository
import cn.traveljournal.app.data.distanceKm
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.glass.*
import cn.traveljournal.app.ui.glass.SquircleShape
import cn.traveljournal.app.ui.i18n.LocalStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TripListScreen(
    repo: TripRepository,
    onAdd: () -> Unit, onEdit: (String) -> Unit
) {
    val trips by repo.trips.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val s = LocalStrings.current
    var syncing by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<String?>(null) }
    val photos by repo.photos.collectAsState(initial = emptyList())
    val photosByTrip = photos.groupBy { it.tripId }
    val totalKm = trips.sumOf { distanceKm(it.fromLat, it.fromLng, it.toLat, it.toLng) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶部标题栏
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidTitle(
                    s.tabTrips,
                    if (trips.isEmpty()) s.listEmptySubtitle
                    else s.listSummary(trips.size, "%.0f".format(totalKm))
                )
                Spacer(Modifier.weight(1f))
                GlassIconButton(Icons.Default.Share, s.shareCard) { showShare = true }
                Spacer(Modifier.width(10.dp))
                GlassIconButton(Icons.Default.Refresh, s.cloudSync, enabled = !syncing) {
                    scope.launch {
                        syncing = true
                        repo.sync()
                            .onSuccess { Toast.makeText(ctx, s.synced(it), Toast.LENGTH_SHORT).show() }
                            .onFailure { Toast.makeText(ctx, s.syncFailed(it.message.orEmpty()), Toast.LENGTH_SHORT).show() }
                        syncing = false
                    }
                }
            }

            if (trips.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(30.dp)) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 44.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier.size(64.dp).clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(IOSBlue.copy(0.9f), Color(0xFF7B61FF)))),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.Send, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
                            Spacer(Modifier.height(16.dp))
                            Text(s.emptyTitle, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp)
                            Spacer(Modifier.height(6.dp))
                            Text(s.emptyBody,
                                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.55f),
                                lineHeight = 20.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 190.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(trips, key = { it.id }) { t ->
                        TripGlassCard(
                            modifier = Modifier.animateItemPlacement(
                                // 流畅档不给位移留时间：卡片直接落到新位置，省掉连续的布局动画
                                animationSpec = if (LocalGlassLevel.current == GlassLevel.SMOOTH)
                                    tween(durationMillis = 0) else
                                    spring(dampingRatio = 0.82f, stiffness = 420f)
                            ),
                            t = t,
                            photo = photosByTrip[t.id]?.firstOrNull()?.path,
                            photoCount = photosByTrip[t.id]?.size ?: 0,
                            onClick = { onEdit(t.id) },
                            onPhotoClick = { path -> viewing = path },
                            onDelete = { scope.launch { repo.delete(t.id) } }
                        )
                    }
                }
            }
        }

        // 悬浮新增按钮
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(600f), label = "fab")
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 22.dp, bottom = 88.dp)
                .size(58.dp)
                .graphicsLayerScale(scale)
                .shadow(20.dp, CircleShape,
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF3A9DFF), MaterialTheme.colorScheme.primary)))
                .border(1.dp, Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = 0.6f), Color.Transparent)),
                    CircleShape)
                .padding(6.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)))
                .clickable(interactionSource = interaction, indication = null) { onAdd() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, s.addTrip, tint = Color.White, modifier = Modifier.size(27.dp))
        }
    }

    if (showShare) {
        ShareSheet(trips = trips, onDismiss = { showShare = false })
    }
    viewing?.let { path -> PhotoViewer(path) { viewing = null } }
}

@Composable
fun TripGlassCard(
    t: TripEntity,
    photo: String? = null,
    photoCount: Int = 0,
    onClick: () -> Unit,
    onPhotoClick: (String) -> Unit = {},
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val km = distanceKm(t.fromLat, t.fromLng, t.toLat, t.toLng)
    val isFlight = t.type == "flight"
    val accent = if (isFlight) IOSBlue else IOSGreen
    GlassCard(Modifier.fillMaxWidth().then(modifier), shape = SquircleShape(26.dp), elevation = 14.dp, onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 图标徽章
            Box(
                Modifier.size(46.dp).clip(SquircleShape(14.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(0.95f), accent.copy(0.65f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isFlight) Icons.Default.Send else Icons.Default.Star,
                    null, tint = Color.White, modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${t.fromName} → ${t.toName}",
                    fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val meta = listOf(
                    t.date,
                    t.number.ifBlank { if (isFlight) s.flightWord else s.trainWord },
                    "${"%.0f".format(km)} km"
                ).joinToString("  ·  ")
                if (t.timeRange.isNotBlank()) {
                    Text(
                        t.timeRange,
                        fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                        color = accent.copy(alpha = 0.95f)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        meta,
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.45f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        meta,
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.5f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (t.note.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(t.note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.42f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (photo != null) {
                Spacer(Modifier.width(8.dp))
                Box {
                    PhotoThumb(
                        path = photo,
                        size = 42.dp,
                        corner = 12.dp,
                        onOpen = { onPhotoClick(photo) }
                    )
                    if (photoCount > 1) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text("$photoCount", color = Color.White, fontSize = 9.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable { onDelete() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Delete, s.delete, tint = MaterialTheme.colorScheme.onSurface.copy(0.35f),
                    modifier = Modifier.size(17.dp))
            }
        }
    }
}
