package cn.traveljournal.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.traveljournal.app.data.BackupService
import cn.traveljournal.app.data.Prefs
import cn.traveljournal.app.data.TripRepository
import cn.traveljournal.app.data.WebDavStore
import cn.traveljournal.app.ui.*
import cn.traveljournal.app.ui.glass.AuroraBackground
import cn.traveljournal.app.ui.glass.liquidGlass
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = TripRepository(applicationContext)
        setContent {
            AppTheme {
                var agreed by remember { mutableStateOf(Prefs.isAgreed(this)) }
                val ctx = this

                Box(Modifier.fillMaxSize()) {
                    AuroraBackground()

                    if (!agreed) {
                        // 首次启动：必须先同意用户协议，此时不发起任何联网请求
                        AgreementScreen(
                            onAgree = {
                                Prefs.setAgreed(ctx)
                                agreed = true
                            },
                            onReject = { finish() }
                        )
                    } else {
                        MainShell(repo = repo)
                    }
                }
            }
        }
    }
}

/** 主界面：行程 / 总览 / 我的 三个标签 + 悬浮玻璃标签栏 */
@Composable
private fun MainShell(repo: TripRepository) {
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showAgreement by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }

    // 每天首次启动静默备份一次（需用户开启自动备份）
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        if (!WebDavStore.isAutoDaily(ctx)) return@LaunchedEffect
        val cfg = WebDavStore.load(ctx)
        if (!cfg.isReady) return@LaunchedEffect
        val last = WebDavStore.lastBackupAt(ctx)
        if (System.currentTimeMillis() - last < 24 * 3600_000L) return@LaunchedEffect
        BackupService.backup(repo, cfg).onSuccess { (name, _) ->
            WebDavStore.noteBackup(ctx, System.currentTimeMillis(), name)
        }
    }

    if (showBackup) {
        BackupScreen(repo = repo, onBack = { showBackup = false })
        return
    }

    if (showAgreement) {
        AgreementScreen(
            onAgree = { showAgreement = false },
            onReject = { showAgreement = false },
            viewMode = true,
            onBack = { showAgreement = false }
        )
        return
    }

    if (showEditor) {
        TripEditScreen(
            repo = repo, tripId = editing,
            onDone = { showEditor = false; editing = null }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        when (tab) {
            0 -> TripListScreen(
                repo = repo,
                onAdd = { editing = null; showEditor = true },
                onEdit = { editing = it; showEditor = true }
            )
            1 -> OverviewScreen(repo = repo)
            else -> AboutScreen(
                onOpenAgreement = { showAgreement = true },
                onOpenBackup = { showBackup = true }
            )
        }
        GlassTabBar(
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
        )
    }
}

/** 悬浮液态玻璃标签栏，指示器胶囊平滑滑动 */
@Composable
fun GlassTabBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val tabs = listOf(
        Triple("我的行程", Icons.Default.List, 0),
        Triple("足迹总览", Icons.Default.Place, 1),
        Triple("我的", Icons.Default.Person, 2)
    )
    BoxWithConstraints(
        modifier
            .width(300.dp)
            .height(62.dp)
            .liquidGlass(RoundedCornerShape(31.dp), elevation = 22.dp)
    ) {
        val itemW = maxWidth / tabs.size
        val indicatorX by animateDpAsState(
            targetValue = itemW * selected,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
            label = "indicator"
        )
        // 选中胶囊（实心蓝渐变 + 高光边，模拟玻璃内胆）
        val primary = MaterialTheme.colorScheme.primary
        Box(
            Modifier
                .offset(x = indicatorX)
                .width(itemW)
                .fillMaxHeight()
                .padding(7.dp)
                .shadow(12.dp, RoundedCornerShape(24.dp),
                    ambientColor = primary.copy(alpha = 0.35f),
                    spotColor = primary.copy(alpha = 0.4f))
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2F95FF), primary)))
                .border(1.dp, Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = 0.6f), Color.Transparent, Color.White.copy(alpha = 0.18f))),
                    RoundedCornerShape(24.dp))
        )
        Row(Modifier.fillMaxSize()) {
            tabs.forEach { (label, icon, index) ->
                val active = selected == index
                val contentColor by animateColorAsState(
                    if (active) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    label = "c"
                )
                val interaction = remember { MutableInteractionSource() }
                Column(
                    Modifier
                        .width(itemW)
                        .fillMaxHeight()
                        .clickable(interactionSource = interaction, indication = null) { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(icon, label, tint = contentColor, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(label, color = contentColor, fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
}
