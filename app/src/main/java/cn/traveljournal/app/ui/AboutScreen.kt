package cn.traveljournal.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.traveljournal.app.BuildConfig
import cn.traveljournal.app.data.Prefs
import cn.traveljournal.app.data.remote.UpdateChecker
import cn.traveljournal.app.ui.glass.*
import kotlinx.coroutines.launch

private const val REPO_URL = "https://github.com/xiaomingtx2012/TravelJournal"
private const val AUTHOR = "xiaomingtx2012"

/** 关于页：应用信息、版本更新、作者、协议入口 */
@Composable
fun AboutScreen(
    autoCheck: Boolean = true,
    onOpenAgreement: () -> Unit = {},
    onOpenBackup: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val textColor = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary

    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateChecker.Result?>(null) }
    var checkedOnce by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }

    fun openUrl(url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun doCheck(force: Boolean) {
        if (checking) return
        checking = true
        failed = false
        scope.launch {
            val r = UpdateChecker.check(force)
            checking = false
            checkedOnce = true
            if (r == null) {
                failed = true
            } else {
                result = r
                Prefs.saveCheckResult(ctx, System.currentTimeMillis(), r.latestVersion, r.pageUrl)
            }
        }
    }

    // 进入页面自动查一次（6 小时内不重复请求，省 GitHub 限流额度）
    LaunchedEffect(Unit) {
        if (!autoCheck) return@LaunchedEffect
        val last = Prefs.lastCheckAt(ctx)
        if (UpdateChecker.cacheExpired(last, System.currentTimeMillis())) doCheck(false)
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(8.dp))
        LiquidTitle("我的", "关于这个应用与它的作者")
        Spacer(Modifier.height(16.dp))

        /* ---------- 应用名片 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(28.dp)) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(58.dp)
                        .clip(SquircleShape(17.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF2F95FF), primary))),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✈️", fontSize = 27.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("行程足迹", fontSize = 19.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp, color = textColor)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "v${BuildConfig.VERSION_NAME} · MIT 开源许可",
                        fontSize = 12.5.sp, color = textColor.copy(alpha = 0.55f)
                    )
                }
                if (result?.hasUpdate == true) {
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF453A)))
                        Spacer(Modifier.width(5.dp))
                        Text("有新版本", fontSize = 11.5.sp, color = primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 版本更新 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Row(
                Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("版本更新", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when {
                            checking -> "正在向 GitHub 查询…"
                            failed -> "网络不可用，请稍后重试"
                            result?.hasUpdate == true ->
                                "v${result?.currentVersion} → v${result?.latestVersion} 可用"
                            result != null -> "v${result?.currentVersion} · 已是最新版本"
                            else -> "v${BuildConfig.VERSION_NAME} · 尚未检查"
                        },
                        fontSize = 12.5.sp,
                        color = when {
                            failed -> Color(0xFFFF453A)
                            result?.hasUpdate == true -> primary
                            else -> textColor.copy(alpha = 0.52f)
                        },
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.width(12.dp))
                GlassButton(
                    text = if (result?.hasUpdate == true) "查看更新" else "检查更新",
                    onClick = {
                        if (result?.hasUpdate == true) showDialog = true else doCheck(true)
                    },
                    icon = if (result?.hasUpdate == true) Icons.Default.Check else Icons.Default.Refresh,
                    loading = checking,
                    accent = result?.hasUpdate == true,
                    enabled = !checking
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 作者 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF6EA8FF), Color(0xFF5FE3D0))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("T", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(AUTHOR, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                        Spacer(Modifier.height(2.dp))
                        Text("独立开发者 · Android / Kotlin", fontSize = 12.sp,
                            color = textColor.copy(alpha = 0.55f))
                    }
                }
                Spacer(Modifier.height(14.dp))
                LinkRow("GitHub 仓库", "github.com/xiaomingtx2012/TravelJournal") { openUrl(REPO_URL) }
                Spacer(Modifier.height(8.dp))
                LinkRow("问题反馈", "提交 Issue 告诉我哪里不好用") { openUrl("$REPO_URL/issues") }
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 数据备份 ---------- */
        val lastBackup = remember { cn.traveljournal.app.data.WebDavStore.lastBackupAt(ctx) }
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(vertical = 6.dp)) {
                MenuRow(
                    "WebDAV 备份",
                    if (lastBackup > 0)
                        "上次备份 ${java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date(lastBackup))}"
                    else "坚果云 / Nextcloud / 群晖"
                ) { onOpenBackup() }
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 条款与说明 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(vertical = 6.dp)) {
                MenuRow("用户协议与隐私政策", "首次使用需同意") { onOpenAgreement() }
                Divider()
                MenuRow("开源许可", "MIT License") { openUrl("$REPO_URL/blob/main/LICENSE") }
                Divider()
                MenuRow("版本更新日志", "查看历史版本") { openUrl("$REPO_URL/releases") }
            }
        }

        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                "© 2026 行程足迹 · 用 Kotlin 与 Jetpack Compose 写成",
                fontSize = 11.5.sp, color = textColor.copy(alpha = 0.4f)
            )
        }
        Spacer(Modifier.height(110.dp))
    }

    if (showDialog && result != null) {
        UpdateDialog(
            result = result!!,
            onDismiss = { showDialog = false },
            onDownload = {
                showDialog = false
                openUrl(result!!.apkUrl ?: result!!.pageUrl)
            },
            onOpenPage = { openUrl(result!!.pageUrl) }
        )
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp)
    ) {
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, fontSize = 11.5.sp, color = textColor.copy(alpha = 0.45f))
    }
}

@Composable
private fun MenuRow(title: String, subtitle: String, onClick: () -> Unit) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textColor.copy(alpha = 0.92f))
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.5.sp, color = textColor.copy(alpha = 0.45f))
        }
        Text("›", fontSize = 20.sp, color = textColor.copy(alpha = 0.3f))
    }
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    )
}

/** 更新详情弹窗：玻璃卡片 + 更新日志 */
@Composable
private fun UpdateDialog(
    result: UpdateChecker.Result,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onOpenPage: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp),
            shape = SquircleShape(30.dp),
            elevation = 26.dp
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
            UpdateDialogContent(
                result = result,
                onDismiss = onDismiss,
                onDownload = onDownload,
                onOpenPage = onOpenPage
            )
            }
        }
    }
}

/** 弹窗本体，抽出来便于 UI 快照测试 */
@Composable
internal fun UpdateDialogContent(
    result: UpdateChecker.Result,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onOpenPage: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Column(Modifier.padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(SquircleShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF2F95FF), MaterialTheme.colorScheme.primary)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Refresh, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("发现新版本", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(Modifier.height(2.dp))
                Text(
                    "v${result.currentVersion} → v${result.latestVersion}",
                    fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text("更新内容", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = textColor.copy(alpha = 0.8f))
        Spacer(Modifier.height(8.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(SquircleShape(16.dp))
                .background(textColor.copy(alpha = 0.045f))
                .border(1.dp, textColor.copy(alpha = 0.06f), SquircleShape(16.dp))
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                ReleaseNotes(result.notes.ifBlank { "# 本次更新\n· 修复已知问题\n· 优化使用体验" })
            }
        }

        Spacer(Modifier.height(18.dp))
        GlassButton(
            text = "下载更新",
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            accent = true
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton("查看详情", onClick = onOpenPage, modifier = Modifier.weight(1f))
            GlassButton("稍后再说", onClick = onDismiss, modifier = Modifier.weight(1f))
        }
    }
}

/** 把 Release 说明里的简易 Markdown 渲染为「小标题 + 条目」，避免整段挤在一起 */
@Composable
private fun ReleaseNotes(notes: String) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val lines = notes.lines().map { it.trim() }.filter { it.isNotEmpty() }
    lines.forEachIndexed { index, raw ->
        val plain = raw.replace("**", "").trim()
        val isHeading = raw.startsWith("#") ||
            (!plain.startsWith("·") && !plain.startsWith("-") && !plain.startsWith("*") &&
                plain.length <= 14 && !plain.contains("。") && !plain.contains("，"))
        val text = raw
            .replace(Regex("^#{1,6}\\s*"), "")
            .replace(Regex("^[-*+]\\s+"), "· ")
            .replace("**", "")
            .trim()
        if (isHeading) {
            if (index > 0) Spacer(Modifier.height(11.dp))
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = textColor.copy(alpha = 0.88f))
            Spacer(Modifier.height(4.dp))
        } else {
            Text(text, fontSize = 12.5.sp, lineHeight = 20.sp,
                color = textColor.copy(alpha = 0.68f))
        }
    }
}
