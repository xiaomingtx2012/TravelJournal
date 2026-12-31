package cn.traveljournal.app.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.traveljournal.app.data.ParsedTicket
import cn.traveljournal.app.data.TicketOcr
import cn.traveljournal.app.data.TicketParser
import cn.traveljournal.app.data.TripRepository
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.data.remote.Place
import cn.traveljournal.app.data.remote.TrainStop
import cn.traveljournal.app.ui.glass.*
import cn.traveljournal.app.ui.glass.SquircleShape
import cn.traveljournal.app.ui.i18n.LocalStrings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripEditScreen(repo: TripRepository, tripId: String?, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val s = LocalStrings.current
    val trips by repo.trips.collectAsState(initial = emptyList())
    val existing = trips.find { it.id == tripId }

    // 新建时先给一个 id，照片与行程绑定后才好落库；取消时把照片一并清理掉
    val currentId = remember(tripId) { tripId ?: UUID.randomUUID().toString() }
    val allPhotos by repo.photos.collectAsState(initial = emptyList())
    val myPhotos = allPhotos.filter { it.tripId == currentId }

    var type by remember { mutableStateOf(existing?.type ?: "train") }
    var number by remember { mutableStateOf(existing?.number ?: "") }
    var date by remember {
        mutableStateOf(existing?.date ?: java.time.LocalDate.now().toString())
    }
    var departTime by remember { mutableStateOf(existing?.departTime ?: "") }
    var arriveTime by remember { mutableStateOf(existing?.arriveTime ?: "") }
    var arriveOffset by remember { mutableStateOf(existing?.arriveDayOffset ?: 0) }
    var fromTerminal by remember { mutableStateOf(existing?.fromTerminal ?: "") }
    var toTerminal by remember { mutableStateOf(existing?.toTerminal ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var from by remember { mutableStateOf<Place?>(null) }
    var to by remember { mutableStateOf<Place?>(null) }

    var looking by remember { mutableStateOf(false) }
    var stops by remember { mutableStateOf<List<TrainStop>>(emptyList()) }
    var trainNo by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf<String?>(null) }

    val pickPhotos = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            var failed = 0
            uris.forEach { uri -> repo.addPhoto(currentId, uri).onFailure { failed++ } }
            if (failed > 0) Toast.makeText(ctx, s.photosLocalOnly, Toast.LENGTH_SHORT).show()
        }
    }

    var recognizing by remember { mutableStateOf(false) }

    fun matchStop(list: List<TrainStop>, text: String?): TrainStop? {
        val q = text?.trim()?.removeSuffix("站")?.takeIf { it.isNotBlank() } ?: return null
        return list.firstOrNull { it.n == q }
            ?: list.firstOrNull { it.n.contains(q) || q.contains(it.n) }
    }

    suspend fun searchOne(q: String?, kind: String): Place? {
        if (q.isNullOrBlank()) return null
        return runCatching { repo.searchPlaces(q, kind).firstOrNull() }.getOrNull()
    }

    // 图片识别：端侧 OCR → 解析票面 → 回填表单（识别图同时存进本行程的照片）
    suspend fun recognizeIntoForm(uri: Uri) {
        recognizing = true
        try {
            repo.addPhoto(currentId, uri)
            val text = TicketOcr.recognize(ctx, uri).getOrElse {
                Toast.makeText(ctx, s.recognizeFailed, Toast.LENGTH_LONG).show()
                return
            }
            val parsed: ParsedTicket = TicketParser.parse(text.lines) ?: run {
                Toast.makeText(ctx, s.recognizeFailed, Toast.LENGTH_LONG).show()
                return
            }

            type = parsed.type
            number = parsed.number
            parsed.date?.let { date = it }
            parsed.departTime?.let { departTime = it }
            parsed.arriveTime?.let { arriveTime = it }
            if (!parsed.seat.isNullOrBlank() && note.isBlank()) note = parsed.seat

            if (parsed.type == "flight") {
                val r = runCatching { repo.lookup(parsed.number, date.trim(), "flight") }.getOrNull()
                if (r != null && r.found && r.from != null && r.to != null) {
                    from = r.from; to = r.to
                    r.departTime?.takeIf { it.isNotBlank() }?.let { departTime = it }
                    r.arriveTime?.takeIf { it.isNotBlank() }?.let { arriveTime = it }
                    arriveOffset = r.arriveDayOffset ?: 0
                    fromTerminal = r.fromTerminal.orEmpty()
                    toTerminal = r.toTerminal.orEmpty()
                } else {
                    searchOne(parsed.fromText, "airport")?.let { from = it }
                    searchOne(parsed.toText, "airport")?.let { to = it }
                }
            } else {
                val resp = runCatching { repo.trainStops(parsed.number, date.trim()) }.getOrNull()
                val stops = resp?.stops
                if (resp?.found == true && !stops.isNullOrEmpty()) {
                    matchStop(stops, parsed.fromText)?.let { st ->
                        from = Place(st.n, st.c, st.t, st.code, st.lat, st.lng)
                        st.depart?.takeIf { it.isNotBlank() }?.let { departTime = it }
                    }
                    matchStop(stops, parsed.toText)?.let { st ->
                        to = Place(st.n, st.c, st.t, st.code, st.lat, st.lng)
                        st.arrive?.takeIf { it.isNotBlank() }?.let { arriveTime = it }
                    }
                }
                if (from == null) searchOne(parsed.fromText, "train")?.let { from = it }
                if (to == null) searchOne(parsed.toText, "train")?.let { to = it }
            }
            val doneMsg = if (from != null && to != null) s.recognized(from!!.n, to!!.n)
                else s.recognizeDone(parsed.number)
            Toast.makeText(ctx, doneMsg, Toast.LENGTH_LONG).show()
        } finally {
            recognizing = false
        }
    }

    val pickTicket = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) scope.launch { recognizeIntoForm(uri) }
    }

    LaunchedEffect(existing) {
        existing?.let {
            from = Place(it.fromName, "", it.type, null, it.fromLat, it.fromLng)
            to = Place(it.toName, "", it.type, null, it.toLat, it.toLng)
            // 进程被回收后重进页面时补一次，已填过的不覆盖
            if (departTime.isBlank()) departTime = it.departTime
            if (arriveTime.isBlank()) arriveTime = it.arriveTime
            if (arriveOffset == 0) arriveOffset = it.arriveDayOffset
            if (fromTerminal.isBlank()) fromTerminal = it.fromTerminal
            if (toTerminal.isBlank()) toTerminal = it.toTerminal
        }
    }

    val timesValid = isValidTime(departTime) && isValidTime(arriveTime)
    val canSave = from != null && to != null && date.isNotBlank() && timesValid

    fun back() {
        if (existing == null) {
            // 新建中途退出：回收刚拍的照片，避免留下孤儿文件
            scope.launch { repo.deletePhotosOf(currentId) }
        }
        onDone()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // 顶部操作栏
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, s.back) { back() }
            Spacer(Modifier.width(12.dp))
            Text(
                if (existing == null) s.newTrip else s.editTrip,
                fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp
            )
            Spacer(Modifier.weight(1f))
            GlassButton(s.save, onClick = {
                scope.launch {
                    repo.save(
                        TripEntity(
                            id = currentId,
                            type = type, number = number.trim(),
                            fromName = from!!.n, fromLat = from!!.lat, fromLng = from!!.lng,
                            toName = to!!.n, toLat = to!!.lat, toLng = to!!.lng,
                            date = date.trim(), note = note.trim(),
                            departTime = padTime(departTime),
                            arriveTime = padTime(arriveTime),
                            arriveDayOffset = arriveOffset,
                            fromTerminal = fromTerminal,
                            toTerminal = toTerminal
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
                if (existing == null) s.recordJourney else s.editJourney,
                s.lookupHint
            )
            RecognizeTicketCard(busy = recognizing) {
                if (!recognizing) {
                    pickTicket.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            }
            GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(30.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // 类型切换
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassTag(s.trainTag, type == "train") { type = "train" }
                        GlassTag(s.flightTag, type == "flight") { type = "flight" }
                    }
                    GlassTextField(
                        value = number, onValueChange = { number = it },
                        label = if (type == "flight") s.flightNo else s.trainNo,
                        placeholder = if (type == "flight") s.flightNoHint else s.trainNoHint
                    )
                    GlassButton(
                        text = if (type == "flight") s.lookupFlight else s.lookupStops,
                        icon = Icons.Default.Search,
                        loading = looking,
                        enabled = number.isNotBlank() && !looking,
                        onClick = {
                            scope.launch {
                                looking = true
                                if (type == "train") {
                                    runCatching { repo.trainStops(number.trim(), date.trim()) }
                                        .onSuccess { r ->
                                            if (r.found && !r.stops.isNullOrEmpty()) {
                                                stops = r.stops; trainNo = r.trainNo ?: number.trim()
                                                showPicker = true
                                            } else Toast.makeText(ctx, r.message ?: s.notFoundTrain,
                                                Toast.LENGTH_LONG).show()
                                        }
                                        .onFailure { Toast.makeText(ctx, s.lookupFailed(it.message.orEmpty()),
                                            Toast.LENGTH_LONG).show() }
                                } else {
                                    runCatching { repo.lookup(number.trim(), date.trim(), "flight") }
                                        .onSuccess { r ->
                                            if (r.found && r.from != null && r.to != null) {
                                                r.callsign?.let { number = it }
                                                from = r.from; to = r.to
                                                r.departTime?.takeIf { it.isNotBlank() }?.let { departTime = it }
                                                r.arriveTime?.takeIf { it.isNotBlank() }?.let { arriveTime = it }
                                                arriveOffset = r.arriveDayOffset ?: 0
                                                fromTerminal = r.fromTerminal.orEmpty()
                                                toTerminal = r.toTerminal.orEmpty()
                                                val msg = if (r.dateExact == false)
                                                    s.routeApprox(r.from.n, r.to.n)
                                                else s.recognized(r.from.n, r.to.n)
                                                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                                            } else Toast.makeText(ctx, r.message ?: s.notFound,
                                                Toast.LENGTH_LONG).show()
                                        }
                                        .onFailure { Toast.makeText(ctx, s.lookupFailed(it.message.orEmpty()),
                                            Toast.LENGTH_LONG).show() }
                                }
                                looking = false
                            }
                        }
                    )
                    GlassTextField(
                        value = date, onValueChange = { date = it },
                        label = s.dateLabel, placeholder = "2026-11-28"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TimeField(
                            label = s.departTimeLabel, value = departTime,
                            modifier = Modifier.weight(1f)
                        ) { departTime = it }
                        TimeField(
                            label = s.arriveTimeLabel, value = arriveTime,
                            modifier = Modifier.weight(1f)
                        ) { arriveTime = it }
                    }
                    if (fromTerminal.isNotBlank() || toTerminal.isNotBlank() || arriveOffset > 0) {
                        val terminals = listOf(fromTerminal, toTerminal)
                            .filter { it.isNotBlank() }
                            .joinToString(" → ") { "T$it" }
                        Text(
                            listOfNotNull(
                                terminals.takeIf { it.isNotBlank() },
                                if (arriveOffset > 0) "${s.nextDay} +$arriveOffset" else null
                            ).joinToString("   ·   "),
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(0.45f)
                        )
                    }
                    PlaceField(
                        if (type == "flight") s.fromAirport else s.fromStation,
                        repo, type, from
                    ) { from = it }
                    PlaceField(
                        if (type == "flight") s.toAirport else s.toStation,
                        repo, type, to
                    ) { to = it }
                    GlassTextField(
                        value = note, onValueChange = { note = it },
                        label = s.noteLabel, placeholder = s.noteHint
                    )
                }
            }

            // 照片：机场、车站、登机牌，全部留在本机
            GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.photosTitle, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text(s.photosSubtitle, fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(0.45f))
                        }
                        if (myPhotos.isNotEmpty()) {
                            Text(s.photoCount(myPhotos.size), fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(0.4f))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(myPhotos, key = { it.id }) { p ->
                            PhotoThumb(
                                path = p.path,
                                size = 78.dp,
                                onOpen = { viewingPhoto = p.path },
                                onDelete = { scope.launch { repo.deletePhoto(p) } }
                            )
                        }
                        item {
                            AddPhotoTile {
                                pickPhotos.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(s.photosLocalOnly, fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(0.4f), lineHeight = 16.sp)
                }
            }

            Text(
                s.formTip,
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.45f),
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }

    if (showPicker) {
        StopPickerSheet(
            trainNo = trainNo, stops = stops,
            onDismiss = { showPicker = false },
            onConfirm = { a, b, dep, arr ->
                from = a; to = b; number = trainNo
                if (dep.isNotBlank()) departTime = dep
                if (arr.isNotBlank()) arriveTime = arr
                showPicker = false
            }
        )
    }

    viewingPhoto?.let { path ->
        PhotoViewer(path) { viewingPhoto = null }
    }
}

@Composable
private fun AddPhotoTile(onClick: () -> Unit) {
    val s = LocalStrings.current
    val tint = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .size(78.dp)
            .clip(SquircleShape(16.dp))
            .background(tint.copy(alpha = 0.10f))
            .border(1.dp, tint.copy(alpha = 0.35f), SquircleShape(16.dp))
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Add, s.addPhoto, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(s.addPhoto, fontSize = 9.5.sp, color = tint, maxLines = 1)
    }
}

/* ---------- 通用玻璃输入框 ---------- */

@Composable
fun glassFieldColors() = OutlinedTextFieldDefaults.colors(
    // 输入区比卡片底稍深一点，边界才看得出来，不然像浮在玻璃上的散字
    focusedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
    unfocusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f),
    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
    unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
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

/** 精确到分钟的时间输入，可手打也可点右侧时钟选择 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(
    label: String, value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val textColor = MaterialTheme.colorScheme.onSurface

    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(normalizeTimeInput(it)) },
        label = { Text(label) },
        placeholder = { Text("08:25", color = textColor.copy(0.3f)) },
        singleLine = true,
        shape = SquircleShape(16.dp),
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        trailingIcon = {
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .clip(CircleShape)
                    .clickable { showPicker = true }
                    .padding(6.dp)
            ) {
                Text("⏱", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
            }
        },
        modifier = modifier.fillMaxWidth()
    )

    if (showPicker) {
        val parts = value.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
        Dialog(onDismissRequest = { showPicker = false }) {
        PopupEnter {
            GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(28.dp), elevation = 26.dp) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    // 窄屏上 TimePicker 固定宽度会顶出卡片，允许横向滚动
                    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        TimePicker(state = state)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        GlassButton(
                            LocalStrings.current.cancel,
                            onClick = { showPicker = false },
                            modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            LocalStrings.current.confirm,
                            accent = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onValueChange("%02d:%02d".format(state.hour, state.minute))
                                showPicker = false
                            }
                        )
                    }
                }
            }
        
        }}
    }
}

/** 经停站选择面板 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopPickerSheet(
    trainNo: String, stops: List<TrainStop>,
    onDismiss: () -> Unit, onConfirm: (Place, Place, String, String) -> Unit
) {
    var fromIdx by remember { mutableStateOf<Int?>(null) }
    var toIdx by remember { mutableStateOf<Int?>(null) }
    val str = LocalStrings.current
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
                        Text(str.stopPickerTitle(trainNo), fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp)
                        Text(str.stopPickerHint(stops.size),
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
                                    s.arrive?.takeIf { it.isNotBlank() }?.let { str.arriveAt(it) },
                                    s.depart?.takeIf { it.isNotBlank() }?.let { str.departAt(it) }
                                ).joinToString("   ")
                                if (times.isNotBlank()) Text(times, fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(0.45f))
                            }
                            if (isFrom) Pill(str.boardHere, MaterialTheme.colorScheme.primary)
                            if (isTo) Pill(str.alightHere, MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(str.cancel, onClick = onDismiss, modifier = Modifier.weight(1f))
                    GlassButton(
                        str.confirm, accent = true,
                        enabled = fromIdx != null && toIdx != null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val a = stops[fromIdx!!]; val b = stops[toIdx!!]
                            onConfirm(
                                Place(a.n, a.c, a.t, a.code, a.lat, a.lng),
                                Place(b.n, b.c, b.t, b.code, b.lat, b.lng),
                                a.depart.orEmpty(),
                                b.arrive.orEmpty()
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
            placeholder = { Text(LocalStrings.current.searchPlacesHint, color = MaterialTheme.colorScheme.onSurface.copy(0.3f)) },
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

/** 识图填单入口：选一张登机牌 / 车票截图，自动填好表单 */
@Composable
internal fun RecognizeTicketCard(busy: Boolean, onClick: () -> Unit) {
    val s = LocalStrings.current
    val tint = MaterialTheme.colorScheme.primary
    GlassCard(
        Modifier.fillMaxWidth(),
        shape = SquircleShape(26.dp),
        onClick = { if (!busy) onClick() }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(46.dp).clip(SquircleShape(15.dp))
                    .background(tint.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = tint
                    )
                } else {
                    RecognizeGlyph(tint, Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (busy) s.recognizeBusy else s.recognizeTitle,
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (busy) s.recognizePrivacy else s.recognizeSubtitle,
                    fontSize = 11.5.sp, lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(0.5f)
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                tint = MaterialTheme.colorScheme.onSurface.copy(0.35f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** 取景框 + 三行文字：表示「从图片里读出文字」 */
@Composable
private fun RecognizeGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val sw = s * 0.085f
        val arm = s * 0.2f
        val inset = sw / 2f + s * 0.02f
        val l = inset
        val t = inset
        val r = s - inset
        val b = s - inset
        fun seg(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(color, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
        }
        // 四角取景框
        seg(l, t + arm, l, t); seg(l, t, l + arm, t)
        seg(r - arm, t, r, t); seg(r, t, r, t + arm)
        seg(l, b - arm, l, b); seg(l, b, l + arm, b)
        seg(r - arm, b, r, b); seg(r, b, r, b - arm)
        // 中间三行「识别出来的文字」
        seg(s * 0.29f, s * 0.38f, s * 0.71f, s * 0.38f)
        seg(s * 0.29f, s * 0.50f, s * 0.58f, s * 0.50f)
        seg(s * 0.29f, s * 0.62f, s * 0.71f, s * 0.62f)
    }
}
