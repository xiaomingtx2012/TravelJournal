package cn.traveljournal.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.AppTheme
import cn.traveljournal.app.ui.ShareSheetCard
import cn.traveljournal.app.ui.ShareStyle
import cn.traveljournal.app.ui.glass.AuroraBackground
import cn.traveljournal.app.ui.ticket.BoardingPass
import cn.traveljournal.app.ui.ticket.TicketBoxView
import cn.traveljournal.app.ui.ticket.TicketTearPane
import org.junit.Rule
import org.junit.Test

/** 票面相关的截图：票本身、撕到一半、检票面板、集票箱 */
class TicketSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.Light.NoActionBar",
        showSystemUi = false
    )

    private val flight = TripEntity(
        id = "a1b2c3d4-flight",
        type = "flight",
        number = "MU5103",
        fromName = "上海虹桥国际机场", fromLat = 31.1979, fromLng = 121.3363,
        toName = "北京首都国际机场", toLat = 40.0801, toLng = 116.5846,
        date = "2026-12-18", note = "37A 靠窗",
        departTime = "08:25", arriveTime = "10:40",
        fromTerminal = "2", toTerminal = "3"
    )

    private val train = TripEntity(
        id = "e5f6a7b8-train",
        type = "train",
        number = "G1",
        fromName = "北京南站", fromLat = 39.865, fromLng = 116.3789,
        toName = "南京南站", toLat = 31.9695, toLng = 118.7975,
        date = "2026-12-22", note = "商务座",
        departTime = "09:00", arriveTime = "12:38"
    )

    private val collected = listOf(
        flight.copy(id = "k1", tornAt = 1796000000000L, date = "2026-11-20"),
        train.copy(id = "k2", tornAt = 1796100000000L, date = "2026-11-03"),
        flight.copy(id = "k3", number = "CA1832", fromName = "广州白云国际机场",
            toName = "成都天府国际机场", tornAt = 1796200000000L, date = "2026-10-11"),
        train.copy(id = "k4", number = "G7", fromName = "上海虹桥站",
            toName = "杭州东站", tornAt = 1796300000000L, date = "2026-10-02")
    )

    @Test
    fun passLightBoard() = board(dark = false) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            BoardingPass(flight)
            Spacer(Modifier.height(22.dp))
            BoardingPass(train)
        }
    }

    @Test
    fun passDarkBoard() = board(dark = true) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            BoardingPass(flight)
            Spacer(Modifier.height(22.dp))
            BoardingPass(train)
        }
    }

    /** 撕到一半：右侧副票被拉开，两张纸的内侧边缘变成锯齿 */
    @Test
    fun tornEdgeBoard() = board(dark = false) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            BoardingPass(
                flight,
                stubOffsetPx = 150f,
                stubRotation = 4f,
                stubAlpha = 0.92f,
                tear = 0.62f
            )
        }
    }

    @Test
    fun paneIdleBoard() = board(dark = false) {
        TicketTearPane(flight, boxCount = 3, onDismiss = {}, onTorn = {}, onOpenBox = {}, inDialog = false)
    }

    @Test
    fun paneDoneBoard() = board(dark = true) {
        TicketTearPane(flight, boxCount = 3, onDismiss = {}, onTorn = {}, onOpenBox = {},
            inDialog = false, previewDone = true)
    }

    @Test
    fun paneEnglishBoard() = board(dark = false) {
        CompositionLocalProvider(
            cn.traveljournal.app.ui.i18n.LocalStrings provides cn.traveljournal.app.ui.i18n.EnStrings
        ) {
            TicketTearPane(train, boxCount = 3, onDismiss = {}, onTorn = {}, onOpenBox = {}, inDialog = false)
        }
    }

    @Test
    fun ticketBoxBoard() = board(dark = false) {
        TicketBoxView(trips = collected, onOpen = {}, modifier = Modifier.fillMaxSize())
    }

    @Test
    fun listWithTicketsBoard() = board(dark = false) {
        androidx.compose.foundation.lazy.LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 18.dp, end = 18.dp, top = 90.dp, bottom = 40.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cn.traveljournal.app.ui.glass.GlassTag("全部", true) {}
                    cn.traveljournal.app.ui.glass.GlassTag("待检票 2", false) {}
                    cn.traveljournal.app.ui.glass.GlassTag("集票箱 1", false) {}
                }
            }
            item { cn.traveljournal.app.ui.MonthHeader("2026-12", 2) }
            item {
                cn.traveljournal.app.ui.TripGlassCard(
                    flight, pending = true, onClick = {}, onDelete = {}
                )
            }
            item {
                cn.traveljournal.app.ui.TripGlassCard(
                    train.copy(date = "2026-12-02"), collectedNo = "6export".let { "670215" },
                    onClick = {}, onDelete = {}
                )
            }
        }
    }

    /** 主页：标题下就是集票箱入口，撕过的票有个明确落点 */
    @Test
    fun homeBoxEntryBoard() = board(dark = false) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                cn.traveljournal.app.ui.glass.LiquidTitle("我的行程", "共 4 段 · 约 3,240 公里")
                Spacer(Modifier.weight(1f))
                cn.traveljournal.app.ui.glass.GlassIconButton(
                    Icons.Default.Search, null, size = 38.dp
                ) {}
                Spacer(Modifier.width(8.dp))
                cn.traveljournal.app.ui.glass.GlassIconButton(
                    Icons.Default.Share, null, size = 38.dp
                ) {}
            }
            cn.traveljournal.app.ui.TicketBoxEntry(
                count = 3,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 2.dp)
            ) {}
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cn.traveljournal.app.ui.glass.GlassTag("全部", true) {}
                cn.traveljournal.app.ui.glass.GlassTag("待检票 2", false) {}
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                cn.traveljournal.app.ui.TripGlassCard(
                    flight, pending = true, onClick = {}, onDelete = {}
                )
                cn.traveljournal.app.ui.TripGlassCard(
                    train.copy(date = "2026-12-02"), collectedNo = "670215",
                    onClick = {}, onDelete = {}
                )
            }
        }
    }

    /** 分享面板：背后压着一整屏卡片，浮窗必须是实心的，否则两层字叠在一起 */
    @Test
    fun shareSheetBoard() = board(dark = false) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 70.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(5) { i ->
                    cn.traveljournal.app.ui.TripGlassCard(
                        if (i % 2 == 0) flight.copy(id = "s$i") else train.copy(id = "s$i"),
                        onClick = {}, onDelete = {}
                    )
                }
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
            Box(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                ShareSheetCard(
                    style = ShareStyle.OCEAN,
                    onPickStyle = {}, preview = null, generating = false,
                    onShare = {}, onDismiss = {}
                )
            }
        }
    }

    @Test
    fun shareSheetDarkBoard() = board(dark = true) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 70.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(4) { i ->
                    cn.traveljournal.app.ui.TripGlassCard(
                        if (i % 2 == 0) flight.copy(id = "d$i") else train.copy(id = "d$i"),
                        onClick = {}, onDelete = {}
                    )
                }
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
            Box(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                ShareSheetCard(
                    style = ShareStyle.MIDNIGHT,
                    onPickStyle = {}, preview = null, generating = false,
                    onShare = {}, onDismiss = {}
                )
            }
        }
    }

    @Test
    fun ticketBoxEmptyBoard() = board(dark = false) {
        TicketBoxView(trips = emptyList(), onOpen = {}, modifier = Modifier.fillMaxSize())
    }

    private fun board(dark: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
        paparazzi.snapshot {
            val cfg = android.content.res.Configuration().apply {
                if (dark) uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
            CompositionLocalProvider(LocalConfiguration provides cfg) {
                AppTheme {
                    Box(Modifier.fillMaxSize()) {
                        AuroraBackground()
                        content()
                    }
                }
            }
        }
    }
}
