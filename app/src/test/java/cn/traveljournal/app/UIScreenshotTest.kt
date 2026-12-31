package cn.traveljournal.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import cn.traveljournal.app.data.WebDavConfig
import cn.traveljournal.app.data.RemoteBackup
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.*
import cn.traveljournal.app.ui.glass.*
import cn.traveljournal.app.ui.i18n.AppLanguage
import cn.traveljournal.app.ui.i18n.EnStrings
import cn.traveljournal.app.ui.i18n.LocalStrings
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalFoundationApi::class)
class UIScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.Light.NoActionBar",
        showSystemUi = false
    )

    private val trips = listOf(
        TripEntity("1", "flight", "MU5103", "上海虹桥国际机场", 31.1979, 121.3363,
            "北京首都国际机场", 40.0801, 116.5846, "2026-11-20", "37A 靠窗",
            departTime = "08:25", arriveTime = "10:40", fromTerminal = "2", toTerminal = "3"),
        TripEntity("2", "train", "G1", "北京南站", 39.865, 116.3789,
            "南京南站", 31.9695, 118.7975, "2026-11-18", "商务座",
            departTime = "09:00", arriveTime = "12:38"),
        TripEntity("3", "train", "G123", "北京朝阳站", 39.9485, 116.4979,
            "哈尔滨西站", 45.7055, 126.569, "2026-10-02", "",
            departTime = "23:45", arriveTime = "06:12", arriveDayOffset = 1)
    )

    @Test
    fun styleBoard() = listBoard(dark = false)

    @Test
    fun darkListBoard() = listBoard(dark = true)

    private fun listBoard(dark: Boolean) {
        paparazzi.snapshot {
            val night = android.content.res.Configuration().apply {
                uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalConfiguration provides
                    if (dark) night else android.content.res.Configuration()
            ) {
                AppTheme {
                    Box(Modifier.fillMaxSize()) {
                        AuroraBackground()
                        Column(Modifier.fillMaxSize().statusBarsPadding()) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LiquidTitle("我的行程", "共 3 段 · 约 2,486 公里")
                                Spacer(Modifier.weight(1f))
                                GlassIconButton(Icons.Default.Search, "搜索", size = 38.dp) {}
                                Spacer(Modifier.width(8.dp))
                                GlassIconButton(Icons.Default.Share, "分享", size = 38.dp) {}
                                Spacer(Modifier.width(8.dp))
                                GlassIconButton(Icons.Default.Refresh, "同步", size = 38.dp) {}
                            }
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 110.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                stickyHeader { MonthHeader("2026-11", 2) }
                                items(trips.take(2), key = { it.id }) {
                                    TripGlassCard(it, onClick = {}, onDelete = {})
                                }
                                stickyHeader { MonthHeader("2026-10", 1) }
                                items(trips.drop(2), key = { it.id }) {
                                    TripGlassCard(it, onClick = {}, onDelete = {})
                                }
                            }
                        }
                        GlassTabBar(selected = 0, onSelect = {}, modifier = Modifier
                            .align(Alignment.BottomCenter).padding(bottom = 24.dp))
                    }
                }
            }
        }
    }

    @Test
    fun listEmptyBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Column(Modifier.fillMaxSize().statusBarsPadding()) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidTitle("我的行程", "记录你的每一次出发")
                        }
                        EmptyState(
                            "还没有行程", "添加第一段旅程后，这里会按月份把它们排好。",
                            Modifier.fillMaxSize().padding(24.dp),
                            action = {}, actionText = "添加行程"
                        )
                    }
                    GlassTabBar(selected = 0, onSelect = {}, modifier = Modifier
                        .align(Alignment.BottomCenter).padding(bottom = 24.dp))
                }
            }
        }
    }

    @Test
    fun statsBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Column(Modifier.fillMaxSize().statusBarsPadding().padding(18.dp)) {
                        LiquidTitle("足迹总览", "12 座城市 · 8,640 公里轨迹")
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatChip("✈️", "航班", "8", Modifier.weight(1f))
                            StatChip("🚄", "火车", "14", Modifier.weight(1f))
                            StatChip("📍", "城市", "12", Modifier.weight(1f))
                            StatChip("🛣️", "里程", "8,640", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(14.dp))
                        GlassCard(Modifier.fillMaxWidth().height(360.dp)) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("[ 地图区域 ]", color = Color.DarkGray, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun formBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Column(Modifier.fillMaxSize().statusBarsPadding().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassIconButton(Icons.Default.Share, "返回") {}
                            Spacer(Modifier.width(12.dp))
                            Text("新行程", fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            GlassButton("保存", onClick = {}, accent = true)
                        }
                        LiquidTitle("记录一段旅程", "输入航班号/车次可联网自动识别")
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassTag("🚄  火车", true) {}
                                    GlassTag("✈️  航班", false) {}
                                }
                                GlassTextField("G1", {}, "车次", "如 G1")
                                GlassButton("查询全部经停站", onClick = {}, icon = Icons.Default.Search,
                                    modifier = Modifier.fillMaxWidth())
                                GlassTextField("2026-11-28", {}, "日期", "2026-11-28")
                                GlassTextField("北京南站", {}, "出发车站", "输入关键词联网搜索")
                                GlassTextField("", {}, "到达车站", "输入关键词联网搜索")
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun formRecognizeBoard() {
        paparazzi.snapshot {
            AppTheme {
                val s = cn.traveljournal.app.ui.i18n.ZhStrings
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Column(Modifier.fillMaxSize().statusBarsPadding().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassIconButton(Icons.Default.Share, "返回") {}
                            Spacer(Modifier.width(12.dp))
                            Text("新行程", fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            GlassButton("保存", onClick = {}, accent = true)
                        }
                        LiquidTitle(s.recordJourney, s.lookupHint)
                        RecognizeTicketCard(busy = false) {}
                        RecognizeTicketCard(busy = true) {}
                    }
                }
            }
        }
    }

    @Test
    fun formExtrasBoard() {
        paparazzi.snapshot {
            AppTheme {
                val s = cn.traveljournal.app.ui.i18n.ZhStrings
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Column(Modifier.fillMaxSize().statusBarsPadding().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        LiquidTitle(s.recordJourney, s.lookupHint)
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                GlassTextField("2026-11-20", {}, s.dateLabel, "2026-11-28")
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TimeField(s.departTimeLabel, "08:25", Modifier.weight(1f)) {}
                                    TimeField(s.arriveTimeLabel, "10:40", Modifier.weight(1f)) {}
                                }
                                Text("T2 → T3   ·   次日 +1", fontSize = 11.5.sp, color = Color.Gray)
                            }
                        }
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(s.photosTitle, fontSize = 15.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                        Spacer(Modifier.height(2.dp))
                                        Text(s.photosSubtitle, fontSize = 11.5.sp, color = Color.Gray)
                                    }
                                    Text(s.photoCount(3), fontSize = 11.5.sp, color = Color.Gray)
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    repeat(3) { PhotoThumb(path = "/nonexistent/photo$it.jpg", size = 78.dp, onOpen = {}) }
                                    androidx.compose.foundation.layout.Box(
                                        Modifier.size(78.dp)
                                            .clip(cn.traveljournal.app.ui.glass.SquircleShape(16.dp))
                                            .background(Color(0x1A2F95FF)),
                                        contentAlignment = Alignment.Center
                                    ) { Text("＋", color = Color(0xFF2F95FF)) }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(s.photosLocalOnly, fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun shareStylesBoard() {
        paparazzi.snapshot {
            AppTheme {
                val s = cn.traveljournal.app.ui.i18n.ZhStrings
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(18.dp)) {
                                Text(s.shareSheetTitle, fontSize = 17.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Text(s.shareStyleHint, fontSize = 11.5.sp, color = Color.Gray)
                                Spacer(Modifier.height(14.dp))
                                ShareStyleRow(current = ShareStyle.MIDNIGHT, onPick = {})
                                Spacer(Modifier.height(16.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    GlassButton(s.cancel, onClick = {}, modifier = Modifier.weight(1f))
                                    GlassButton(s.shareAction, onClick = {},
                                        modifier = Modifier.weight(1.3f), accent = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun sharePosterOcean() = posterBoard(ShareStyle.OCEAN)

    @Test
    fun sharePosterMidnight() = posterBoard(ShareStyle.MIDNIGHT)

    @Test
    fun sharePosterPaper() = posterBoard(ShareStyle.PAPER)

    @Test
    fun sharePosterSunset() = posterBoard(ShareStyle.SUNSET)

    private fun posterBoard(style: ShareStyle) {
        paparazzi.snapshot {
            val bmp = runCatching {
                ShareCard.render(paparazzi.context, trips, cn.traveljournal.app.ui.i18n.ZhStrings, style, 0.62f)
            }.getOrNull()
            bmp?.let {
                runCatching {
                    java.io.FileOutputStream("/tmp/poster_${style.name}.png").use { out ->
                        it.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                    }
                }
            }
            Box(Modifier.fillMaxSize().background(Color(0xFF0B0E13)), contentAlignment = Alignment.Center) {
                if (bmp != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                    )
                } else {
                    Text("render failed", color = Color.Red)
                }
            }
        }
    }

    @Test
    fun agreementBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    AgreementScreen(onAgree = {}, onReject = {})
                }
            }
        }
    }

    @Test
    fun aboutBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    AboutScreen(autoCheck = false)
                }
            }
        }
    }

    @Test
    fun updateDialogBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            UpdateDialogContent(
                                result = cn.traveljournal.app.data.remote.UpdateChecker.Result(
                                    latestVersion = "2.1.0",
                                    currentVersion = "2.0.0",
                                    hasUpdate = true,
                                    notes = "新增\n· 应用内检查 GitHub 版本更新，发现新版本可直接下载\n· 首次启动展示用户协议与隐私政策\n· 新增「我的」页：作者信息、开源许可、问题反馈\n\n优化\n· 车次经停站加载速度提升\n· 修复深色模式下地图卡片边框过亮的问题",
                                    pageUrl = "https://github.com/xiaomingtx2012/TravelJournal/releases",
                                    apkUrl = null
                                ),
                                onDismiss = {}, onDownload = {}, onOpenPage = {}
                            )
                        }
                    }
                }
            }
        }
    }


    @Test
    fun backupBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    BackupScreenUi(
                        cfg = WebDavConfig(
                            "https://dav.jianguoyun.com/dav/",
                            "traveler@example.com",
                            "app-password",
                            "TravelJournal"
                        ),
                        onCfgChange = {}, onBack = {},
                        testing = false,
                        testResult = true to "连接成功，目录已就绪",
                        working = false,
                        actionResult = true to "已备份 12 条行程（traveljournal-20261128-203512.json）",
                        autoDaily = true, onAutoDailyChange = {},
                        lastAt = 1764323712000L,
                        lastName = "traveljournal-20261128-203512.json",
                        onTest = {}, onSave = {}, onBackup = {}, onRestore = {}
                    )
                }
            }
        }
    }

    @Test
    fun restoreDialogBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            RestoreDialogContent(
                                loading = false, error = null,
                                files = listOf(
                                    RemoteBackup("traveljournal-20261128-203512.json", 8421, 1764323712000L),
                                    RemoteBackup("traveljournal-20261120-091500.json", 8190, 1763644500000L),
                                    RemoteBackup("traveljournal-20261101-183001.json", 7012, 1761993000000L)
                                ),
                                onDismiss = {}, onPick = {}
                            )
                        }
                    }
                }
            }
        }
    }

    /* ---------- 英文界面 ---------- */

    @Test
    fun aboutBoardEn() {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalStrings provides EnStrings) {
                AppTheme {
                    Box(Modifier.fillMaxSize()) {
                        AuroraBackground()
                        AboutScreen(autoCheck = false, language = AppLanguage.EN)
                    }
                }
            }
        }
    }

    @Test
    fun agreementBoardEn() {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalStrings provides EnStrings) {
                AppTheme {
                    Box(Modifier.fillMaxSize()) {
                        AuroraBackground()
                        AgreementScreen(onAgree = {}, onReject = {})
                    }
                }
            }
        }
    }

    @Test
    fun languageDialogBoard() {
        paparazzi.snapshot {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()
                    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            LanguageDialogContent(current = AppLanguage.ZH, onPick = {}, onDismiss = {})
                        }
                    }
                }
            }
        }
    }

    @Test
    fun formBoardEn() {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalStrings provides EnStrings) {
                AppTheme {
                    val s = EnStrings
                    Box(Modifier.fillMaxSize()) {
                        AuroraBackground()
                        Column(Modifier.fillMaxSize().statusBarsPadding().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIconButton(Icons.Default.Share, s.back) {}
                                Spacer(Modifier.width(12.dp))
                                Text(s.newTrip, fontSize = 17.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                Spacer(Modifier.weight(1f))
                                GlassButton(s.save, onClick = {}, accent = true)
                            }
                            LiquidTitle(s.recordJourney, s.lookupHint)
                            GlassCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassTag(s.trainTag, true) {}
                                        GlassTag(s.flightTag, false) {}
                                    }
                                    GlassTextField("G1", {}, s.trainNo, s.trainNoHint)
                                    GlassButton(s.lookupStops, onClick = {}, icon = Icons.Default.Search,
                                        modifier = Modifier.fillMaxWidth())
                                    GlassTextField("2026-11-28", {}, s.dateLabel, "2026-11-28")
                                    GlassTextField("Beijing South", {}, s.fromStation, s.searchPlacesHint)
                                    GlassTextField("", {}, s.toStation, s.searchPlacesHint)
                                    GlassTextField("", {}, s.noteLabel, s.noteHint)
                                }
                            }
                            Text(s.formTip, fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun backupBoardEn() {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalStrings provides EnStrings) {
                AppTheme {
                    val s = EnStrings
                    Box(Modifier.fillMaxSize()) {
                        AuroraBackground()
                        BackupScreenUi(
                            cfg = WebDavConfig(
                                "https://dav.jianguoyun.com/dav/",
                                "traveler@example.com",
                                "app-password",
                                "TravelJournal"
                            ),
                            onCfgChange = {}, onBack = {},
                            testing = false,
                            testResult = true to "Connected, folder is ready",
                            working = false,
                            actionResult = true to s.backedUp(12, "traveljournal-20261128-203512.json"),
                            autoDaily = true, onAutoDailyChange = {},
                            lastAt = 1764323712000L,
                            lastName = "traveljournal-20261128-203512.json",
                            onTest = {}, onSave = {}, onBackup = {}, onRestore = {}
                        )
                    }
                }
            }
        }
    }
}
