package cn.traveljournal.app.ui

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.data.TripRepository
import cn.traveljournal.app.data.distanceKm
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.glass.*
import cn.traveljournal.app.ui.i18n.AppLanguage
import cn.traveljournal.app.ui.i18n.LangRuntime
import cn.traveljournal.app.ui.i18n.LocalStrings
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TripListScreen(
    repo: TripRepository,
    onAdd: () -> Unit, onEdit: (String) -> Unit
) {
    val trips by repo.trips.collectAsState(initial = emptyList())
    val photos by repo.photos.collectAsState(initial = emptyList())
    val photosByTrip = photos.groupBy { it.tripId }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val s = LocalStrings.current

    var syncing by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<TripEntity?>(null) }

    val totalKm = trips.sumOf { distanceKm(it.fromLat, it.fromLng, it.toLat, it.toLng) }
    val words = query.trim()
    val filtered = remember(trips, words) {
        if (words.isEmpty()) trips else trips.filter {
            it.fromName.contains(words, true) || it.toName.contains(words, true) ||
                it.number.contains(words, true) || it.note.contains(words, true) ||
                it.date.contains(words)
        }
    }
    // trips 本身就是按日期倒序出来的，groupBy 会保持这个顺序
    val groups = remember(filtered) { filtered.groupBy { it.date.take(7) } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (searching) {
                SearchHeader(
                    query = query,
                    onQueryChange = { query = it },
                    onClose = { searching = false; query = "" }
                )
            } else {
                Row(
                    Modifier.fillMaxWidth()
                        .padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidTitle(
                        s.tabTrips,
                        if (trips.isEmpty()) s.listEmptySubtitle
                        else s.listSummary(trips.size, "%.0f".format(totalKm))
                    )
                    Spacer(Modifier.weight(1f))
                    GlassIconButton(Icons.Default.Search, s.searchTripsHint, size = 38.dp) { searching = true }
                    Spacer(Modifier.width(8.dp))
                    GlassIconButton(Icons.Default.Share, s.shareCard, size = 38.dp) { showShare = true }
                    Spacer(Modifier.width(8.dp))
                    GlassIconButton(Icons.Default.Refresh, s.cloudSync, size = 38.dp, enabled = !syncing) {
                        scope.launch {
                            syncing = true
                            repo.sync()
                                .onSuccess { Toast.makeText(ctx, s.synced(it), Toast.LENGTH_SHORT).show() }
                                .onFailure { Toast.makeText(ctx, s.syncFailed(it.message.orEmpty()), Toast.LENGTH_SHORT).show() }
                            syncing = false
                        }
                    }
                }
            }

            when {
                trips.isEmpty() -> EmptyState(
                    title = s.emptyTitle,
                    body = s.emptyBody,
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    action = onAdd,
                    actionText = s.addTrip
                )

                filtered.isEmpty() -> EmptyState(
                    title = s.searchEmpty,
                    body = "",
                    search = true,
                    modifier = Modifier.fillMaxSize().padding(24.dp)
                )

                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 190.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    groups.forEach { (month, monthTrips) ->
                        stickyHeader(key = "month-$month") {
                            MonthHeader(month, monthTrips.size)
                        }
                        items(monthTrips, key = { it.id }) { t ->
                            TripGlassCard(
                                modifier = Modifier.animateItemPlacement(
                                    animationSpec = if (LocalGlassLevel.current == GlassLevel.SMOOTH)
                                        tween(durationMillis = 0) else
                                        spring(dampingRatio = 0.82f, stiffness = 420f)
                                ),
                                t = t,
                                photo = photosByTrip[t.id]?.firstOrNull()?.path,
                                photoCount = photosByTrip[t.id]?.size ?: 0,
                                onClick = { onEdit(t.id) },
                                onPhotoClick = { path -> viewing = path },
                                onDelete = { pendingDelete = t }
                            )
                        }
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

    pendingDelete?.let { target ->
        GlassConfirmDialog(
            title = s.deleteTripTitle,
            body = s.deleteTripBody("${target.fromName} → ${target.toName}"),
            confirmText = s.delete,
            cancelText = s.cancel,
            onConfirm = {
                val id = target.id
                pendingDelete = null
                scope.launch { repo.delete(id) }
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

/* ---------------- 搜索栏 ---------------- */

@Composable
private fun SearchHeader(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }

    Row(
        Modifier.fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).height(46.dp)
                .liquidGlass(RoundedCornerShape(50), elevation = 10.dp, cornerRadiusPx = 23f)
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.Icon(
                Icons.Default.Search, null, modifier = Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
            Spacer(Modifier.width(9.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(
                    s.searchTripsHint, fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f),
                    maxLines = 1
                )
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            }
            if (query.isNotEmpty()) {
                androidx.compose.material3.Icon(
                    Icons.Default.Close, s.cancel,
                    modifier = Modifier.size(15.dp).clickable { onQueryChange("") },
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            s.cancel, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable {
                keyboard?.hide()
                onClose()
            }
        )
    }
}

/* ---------------- 月份分组头 ---------------- */

@Composable
fun MonthHeader(month: String, count: Int) {
    val s = LocalStrings.current
    Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)) {
        Box(
            Modifier
                .liquidGlass(RoundedCornerShape(50), elevation = 8.dp, tintAlpha = 1.45f, cornerRadiusPx = 20f)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                "${monthLabel(month)}  ·  ${s.monthTrips(count)}",
                fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
            )
        }
    }
}

fun monthLabel(key: String): String {
    val en = LangRuntime.current == AppLanguage.EN
    return runCatching {
        val d = java.text.SimpleDateFormat("yyyy-MM", Locale.US).parse(key) ?: return@runCatching key
        java.text.SimpleDateFormat(
            if (en) "MMM yyyy" else "yyyy 年 M 月",
            if (en) Locale.ENGLISH else Locale.SIMPLIFIED_CHINESE
        ).format(d)
    }.getOrDefault(key)
}

/* ---------------- 空状态 ---------------- */

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    search: Boolean = false,
    action: (() -> Unit)? = null,
    actionText: String = ""
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(30.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 徽章沿用 App 图标的蓝紫渐变，一眼能认出是同一个应用
                Box(
                    Modifier.size(58.dp)
                        .shadow(16.dp, CircleShape,
                            ambientColor = Color(0xFF2C5CF0).copy(alpha = 0.35f),
                            spotColor = Color(0xFF2C5CF0).copy(alpha = 0.4f))
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF4C97FF), Color(0xFF5B4BF0)))),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Default.Place, null, tint = Color.White,
                        modifier = Modifier.size(27.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    title, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp, textAlign = TextAlign.Center
                )
                if (body.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        body, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.52f)
                    )
                }
                if (action != null) {
                    Spacer(Modifier.height(18.dp))
                    GlassButton(
                        text = actionText,
                        onClick = action,
                        accent = true,
                        icon = Icons.Default.Add
                    )
                }
                if (search) {
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.Icon(
                        Icons.Default.Search, null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                    )
                }
            }
        }
    }
}

/* ---------------- 行程卡片 ---------------- */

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
    var menu by remember { mutableStateOf(false) }

    GlassCard(
        Modifier.fillMaxWidth().then(modifier),
        shape = SquircleShape(26.dp), elevation = 14.dp, onClick = onClick
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).clip(SquircleShape(13.dp))
                        .background(Brush.linearGradient(listOf(accent.copy(0.95f), accent.copy(0.62f)))),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        if (isFlight) Icons.AutoMirrored.Filled.Send else Icons.Default.Star,
                        null, tint = Color.White, modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    // 出发地淡一点、目的地重一点：一上一下读下来就是"从这里到那里"
                    Text(
                        t.fromName, fontSize = 14.5.sp, fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.2).sp, lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        t.toName, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp, lineHeight = 20.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (photo != null) {
                    Spacer(Modifier.width(8.dp))
                    Box {
                        PhotoThumb(path = photo, size = 42.dp, corner = 12.dp, onOpen = { onPhotoClick(photo) })
                        if (photoCount > 1) {
                            Box(
                                Modifier.align(Alignment.BottomEnd)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text("$photoCount", color = Color.White, fontSize = 9.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                Box {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).clickable { menu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Icon(
                            Icons.Default.MoreVert, s.delete,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(s.editTrip, fontSize = 14.sp) },
                            onClick = { menu = false; onClick() }
                        )
                        DropdownMenuItem(
                            text = { Text(s.delete, fontSize = 14.sp, color = Color(0xFFFF453A)) },
                            onClick = { menu = false; onDelete() }
                        )
                    }
                }
            }

            Spacer(Modifier.height(11.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.timeRange.isNotBlank()) {
                    Text(
                        t.timeRange, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                        color = accent.copy(alpha = 0.95f)
                    )
                    Text(
                        "  ·  ", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                    )
                }
                val meta = buildList {
                    add(t.date.drop(5))
                    val no = t.number.ifBlank { if (isFlight) s.flightWord else s.trainWord }
                    if (no.isNotBlank()) add(no)
                    add("${String.format(Locale.US, "%,.0f", km)} km")
                }.joinToString("  ·  ")
                Text(
                    meta, fontSize = 11.5.sp, lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (t.note.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    t.note, fontSize = 12.sp, lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
