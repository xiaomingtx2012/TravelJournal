package cn.traveljournal.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.TripRepository
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.data.remote.Place
import cn.traveljournal.app.data.remote.TrainStop
import cn.traveljournal.app.ui.glass.*
import cn.traveljournal.app.ui.glass.SquircleShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripEditScreen(repo: TripRepository, tripId: String?, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val trips by repo.trips.collectAsState(initial = emptyList())
    val existing = trips.find { it.id == tripId }

    var type by remember { mutableStateOf(existing?.type ?: "train") }
    var number by remember { mutableStateOf(existing?.number ?: "") }
    var date by remember { mutableStateOf(existing?.date ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var from by remember { mutableStateOf<Place?>(null) }
    var to by remember { mutableStateOf<Place?>(null) }

    var looking by remember { mutableStateOf(false) }
    var stops by remember { mutableStateOf<List<TrainStop>>(emptyList()) }
    var trainNo by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(existing) {
        existing?.let {
            from = Place(it.fromName, "", it.type, null, it.fromLat, it.fromLng)
            to = Place(it.toName, "", it.type, null, it.toLat, it.toLng)
        }
    }

    val canSave = from != null && to != null && date.isNotBlank()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // 顶部操作栏
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(Icons.Default.ArrowBack, "返回") { onDone() }
            Spacer(Modifier.width(12.dp))
            Text(
                if (existing == null) "新行程" else "编辑行程",
                fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp
            )
            Spacer(Modifier.weight(1f))
            GlassButton("保存", onClick = {
                scope.launch {
                    repo.save(
                        TripEntity(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            type = type, number = number.trim(),
                            fromName = from!!.n, fromLat = from!!.lat, fromLng = from!!.lng,
                            toName = to!!.n, toLat = to!!.lat, toLng = to!!.lng,
                            date = date.trim(), note = note.trim()
                        )
                    )
                    onDone()
                }
            }, enabled = canSave, accent = true)
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiquidTitle(
                if (existing == null) "记录一段旅程" else "修改行程",
                "输入航班号/车次可联网自动识别"
            )
            GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(30.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // 类型切换
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassTag("🚄  火车", type == "train") { type = "train" }
                        GlassTag("✈️  航班", type == "flight") { type = "flight" }
                    }
                    GlassTextField(
                        value = number, onValueChange = { number = it },
                        label = if (type == "flight") "航班号" else "车次",
                        placeholder = if (type == "flight") "如 CA1234" else "如 G1"
                    )
                    GlassButton(
                        text = if (type == "flight") "联网查询航线" else "查询全部经停站",
                        icon = Icons.Default.Search,
                        loading = looking,
                        enabled = number.isNotBlank() && !looking,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                looking = true
                                if (type == "train") {
                                    runCatching { repo.trainStops(number.trim(), date.trim()) }
                                        .onSuccess { r ->
                                            if (r.found && !r.stops.isNullOrEmpty()) {
                                                stops = r.stops; trainNo = r.trainNo ?: number.trim()
                                                showPicker = true
                                            } else Toast.makeText(ctx, r.message ?: "未查到该车次",
                                                Toast.LENGTH_LONG).show()
                                        }
                                        .onFailure { Toast.makeText(ctx, "查询失败：${it.message}",
                                            Toast.LENGTH_LONG).show() }
                                } else {
                                    runCatching { repo.lookup(number.trim(), date.trim(), type) }
                                        .onSuccess { r ->
                                            if (r.found && r.from != null && r.to != null) {
                                                r.callsign?.let { number = it }
                                                from = r.from; to = r.to
                                                Toast.makeText(ctx, "已识别：${r.from.n} → ${r.to.n}",
                                                    Toast.LENGTH_SHORT).show()
                                            } else Toast.makeText(ctx, r.message ?: "未查到",
                                                Toast.LENGTH_LONG).show()
                                        }
                                        .onFailure { Toast.makeText(ctx, "查询失败：${it.message}",
                                            Toast.LENGTH_LONG).show() }
                                }
                                looking = false
                            }
                        }
                    )
                    GlassTextField(
                        value = date, onValueChange = { date = it },
                        label = "日期", placeholder = "2026-11-28"
                    )
                    PlaceField("出发${if (type == "flight") "机场" else "车站"}", repo, type, from) { from = it }
                    PlaceField("到达${if (type == "flight") "机场" else "车站"}", repo, type, to) { to = it }
                    GlassTextField(
                        value = note, onValueChange = { note = it },
                        label = "备注", placeholder = "选填，比如座位、同行人"
                    )
                }
            }
            Text(
                "小提示：火车可先查经停站，再挑上车站与下车站",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.45f),
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }

    if (showPicker) {
        StopPickerSheet(
            trainNo = trainNo, stops = stops,
            onDismiss = { showPicker = false },
            onConfirm = { a, b -> from = a; to = b; number = trainNo; showPicker = false }
        )
    }
}

/* ---------- 通用玻璃输入框 ---------- */

@Composable
fun glassFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
    unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
    cursorColor = MaterialTheme.colorScheme.primary
)

@Composable
fun GlassTextField(
    value: String, onValueChange: (String) -> Unit,
    label: String, placeholder: String = ""
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = MaterialTheme.colorScheme.onSurface.copy(0.3f)) },
        singleLine = true,
        shape = SquircleShape(16.dp),
        colors = glassFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

/** 经停站选择面板 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopPickerSheet(
    trainNo: String, stops: List<TrainStop>,
    onDismiss: () -> Unit, onConfirm: (Place, Place) -> Unit
) {
    var fromIdx by remember { mutableStateOf<Int?>(null) }
    var toIdx by remember { mutableStateOf<Int?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = 0.28f),
        dragHandle = null
    ) {
        GlassCard(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp),
            shape = SquircleShape(32.dp), elevation = 24.dp
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("$trainNo 经停站", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp)
                        Text("先点上车站，再点下车站 · 共 ${stops.size} 站",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.5f))
                    }
                    Box(
                        Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.heightIn(max = 430.dp)) {
                    itemsIndexed(stops) { idx, s ->
                        val isFrom = fromIdx == idx
                        val isTo = toIdx == idx
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(SquircleShape(14.dp))
                                .background(
                                    when {
                                        isFrom -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        isTo -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                        else -> Color.White.copy(alpha = 0.22f)
                                    }
                                )
                                .clickable {
                                    when {
                                        fromIdx == null -> fromIdx = idx
                                        toIdx == null && idx > (fromIdx ?: -1) -> toIdx = idx
                                        else -> { fromIdx = idx; toIdx = null }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.no ?: "", fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(0.4f),
                                modifier = Modifier.width(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.n, fontSize = 14.5.sp,
                                    fontWeight = if (isFrom || isTo) FontWeight.SemiBold else FontWeight.Normal)
                                val times = listOfNotNull(
                                    s.arrive?.takeIf { it.isNotBlank() }?.let { "到 $it" },
                                    s.depart?.takeIf { it.isNotBlank() }?.let { "发 $it" }
                                ).joinToString("   ")
                                if (times.isNotBlank()) Text(times, fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(0.45f))
                            }
                            if (isFrom) Pill("上车", MaterialTheme.colorScheme.primary)
                            if (isTo) Pill("下车", MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton("取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                    GlassButton(
                        "确定", accent = true,
                        enabled = fromIdx != null && toIdx != null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val a = stops[fromIdx!!]; val b = stops[toIdx!!]
                            onConfirm(
                                Place(a.n, a.c, a.t, a.code, a.lat, a.lng),
                                Place(b.n, b.c, b.t, b.code, b.lat, b.lng)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(color)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 带联网搜索自动补全的地点输入框 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceField(
    label: String, repo: TripRepository, type: String,
    selected: Place?, onSelect: (Place?) -> Unit
) {
    var text by remember(selected) { mutableStateOf(selected?.n ?: "") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var expanded by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    ExposedDropdownMenuBox(expanded = expanded && results.isNotEmpty(),
        onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = text,
            onValueChange = { v ->
                text = v
                onSelect(null)
                job?.cancel()
                if (v.length >= 1) {
                    job = scope.launch {
                        delay(300)
                        runCatching {
                            results = repo.searchPlaces(v, if (type == "flight") "airport" else "train")
                            expanded = results.isNotEmpty()
                        }
                    }
                } else { results = emptyList(); expanded = false }
            },
            label = { Text(label) },
            placeholder = { Text("输入关键词联网搜索", color = MaterialTheme.colorScheme.onSurface.copy(0.3f)) },
            singleLine = true,
            shape = SquircleShape(16.dp),
            colors = glassFieldColors(),
            modifier = Modifier.fillMaxWidth().menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded && results.isNotEmpty(),
            onDismissRequest = { expanded = false }) {
            results.forEach { p ->
                DropdownMenuItem(
                    text = { Text("${p.n} · ${p.c}") },
                    onClick = { text = p.n; onSelect(p); expanded = false }
                )
            }
        }
    }
}
