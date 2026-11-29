package cn.traveljournal.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.traveljournal.app.BuildConfig
import cn.traveljournal.app.R
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.data.PerfProfile
import cn.traveljournal.app.data.Prefs
import cn.traveljournal.app.data.remote.UpdateChecker
import cn.traveljournal.app.ui.glass.*
import cn.traveljournal.app.ui.i18n.AppLanguage
import cn.traveljournal.app.ui.i18n.LocalStrings
import kotlinx.coroutines.launch

private const val REPO_URL = "https://github.com/xiaomingtx2012/TravelJournal"
private const val AUTHOR_DEV = "xiaomingtx2012"
private const val AUTHOR_UI = "15018159913-hash"
private const val PROFILE_DEV = "https://github.com/xiaomingtx2012"
private const val PROFILE_UI = "https://github.com/15018159913-hash"

/** 关于页：应用信息、语言、版本更新、作者、协议入口 */
@Composable
fun AboutScreen(
    autoCheck: Boolean = true,
    onOpenAgreement: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    language: AppLanguage = AppLanguage.ZH,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onLevelChange: (GlassLevel) -> Unit = {},
    onRerunPerf: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val level = LocalGlassLevel.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary

    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateChecker.Result?>(null) }
    var checkedOnce by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    var showLanguage by remember { mutableStateOf(false) }
    var showLevel by remember { mutableStateOf(false) }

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
        LiquidTitle(s.meTitle, s.meSubtitle)
        Spacer(Modifier.height(16.dp))

        /* ---------- 应用名片 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(28.dp)) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                // 直接用桌面图标本身，关于页和外面的图标不会再是两张脸
                Image(
                    painter = painterResource(R.drawable.ic_brand),
                    contentDescription = s.appName,
                    modifier = Modifier.size(58.dp).clip(SquircleShape(17.dp))
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.appName, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp, color = textColor)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "v${BuildConfig.VERSION_NAME} · ${s.mitLicense}",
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
                        Text(s.hasUpdate, fontSize = 11.5.sp, color = primary, fontWeight = FontWeight.SemiBold)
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
                    Text(s.updates, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when {
                            checking -> s.checkingUpdate
                            failed -> s.networkUnavailable
                            result?.hasUpdate == true ->
                                s.updateReady(result?.currentVersion.orEmpty(), result?.latestVersion.orEmpty())
                            result != null -> s.upToDate(result?.currentVersion.orEmpty())
                            else -> s.notChecked(BuildConfig.VERSION_NAME)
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
                    text = if (result?.hasUpdate == true) s.viewUpdate else s.checkUpdate,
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

        /* ---------- 作者：开发 + UI 设计 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text(s.authorsTitle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    color = textColor.copy(alpha = 0.45f), letterSpacing = 0.6.sp)
                Spacer(Modifier.height(14.dp))
                AuthorRow(
                    name = AUTHOR_DEV,
                    role = s.developerRole,
                    badge = "X",
                    gradient = listOf(Color(0xFF6EA8FF), Color(0xFF5FE3D0)),
                    profileHint = s.openProfile
                ) { openUrl(PROFILE_DEV) }
                Spacer(Modifier.height(14.dp))
                AuthorRow(
                    name = AUTHOR_UI,
                    role = s.designRole,
                    badge = "U",
                    gradient = listOf(Color(0xFFFFB07A), Color(0xFFE0629B)),
                    profileHint = s.openProfile
                ) { openUrl(PROFILE_UI) }
                Spacer(Modifier.height(16.dp))
                LinkRow(s.repoTitle, "github.com/xiaomingtx2012/TravelJournal") { openUrl(REPO_URL) }
                Spacer(Modifier.height(8.dp))
                LinkRow(s.feedbackTitle, s.feedbackSubtitle) { openUrl("$REPO_URL/issues") }
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 数据备份 ---------- */
        val lastBackup = remember { cn.traveljournal.app.data.WebDavStore.lastBackupAt(ctx) }
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(vertical = 6.dp)) {
                MenuRow(
                    s.webdavBackup,
                    if (lastBackup > 0)
                        s.lastBackupAt(java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(lastBackup)))
                    else s.davProviders
                ) { onOpenBackup() }
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 通用设置 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(vertical = 6.dp)) {
                MenuRow(
                    s.perfSettingTitle,
                    s.perfSettingSubtitle(
                        when (level) {
                            GlassLevel.RICH -> s.perfRich
                            GlassLevel.BALANCED -> s.perfBalanced
                            GlassLevel.SMOOTH -> s.perfSmooth
                        }
                    )
                ) { showLevel = true }
                Divider()
                MenuRow(
                    s.language,
                    if (language == AppLanguage.EN) s.languageEn else s.languageZh
                ) { showLanguage = true }
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 条款与说明 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(vertical = 6.dp)) {
                MenuRow(s.termsTitle, s.termsSubtitle) { onOpenAgreement() }
                Divider()
                MenuRow(s.licenseTitle, "MIT License") { openUrl("$REPO_URL/blob/main/LICENSE") }
                Divider()
                MenuRow(s.changelogTitle, s.changelogSubtitle) { openUrl("$REPO_URL/releases") }
            }
        }

        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                s.copyright,
                fontSize = 11.5.sp, color = textColor.copy(alpha = 0.4f)
            )
        }
        Spacer(Modifier.height(110.dp))
    }

    if (showLevel) {
        LevelDialog(
            current = level,
            onPick = {
                PerfProfile.setLevel(ctx, it)
                onLevelChange(it)
                showLevel = false
            },
            onRerun = { showLevel = false; onRerunPerf() },
            onDismiss = { showLevel = false }
        )
    }

    if (showLanguage) {
        LanguageDialog(
            current = language,
            onPick = { onLanguageChange(it); showLanguage = false },
            onDismiss = { showLanguage = false }
        )
    }

    // 拿一份局部快照：弹窗回调里再去读 result 可能已经被下一次检查改写
    val update = result
    if (showDialog && update != null) {
        UpdateDialog(
            result = update,
            onDismiss = { showDialog = false },
            onDownload = {
                showDialog = false
                openUrl(update.apkUrl ?: update.pageUrl)
            },
            onOpenPage = { openUrl(update.pageUrl) }
        )
    }
}

@Composable
internal fun LanguageDialog(
    current: AppLanguage,
    onPick: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        PopupEnter {
        GlassCard(
            Modifier.fillMaxWidth(),
            shape = SquircleShape(28.dp),
            elevation = 26.dp
        ) {
            LanguageDialogContent(current = current, onPick = onPick, onDismiss = onDismiss)
        }
    
        }}
}

/** 弹窗本体，抽出来便于 UI 快照测试 */
@Composable
internal fun LanguageDialogContent(
    current: AppLanguage,
    onPick: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val textColor = MaterialTheme.colorScheme.onSurface
    Column(Modifier.padding(20.dp)) {
        Text(s.languageTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor)
        Spacer(Modifier.height(14.dp))
        LanguageOption(
            title = s.languageZh,
            subtitle = "简体中文 · Chinese (Simplified)",
            selected = current == AppLanguage.ZH
        ) { onPick(AppLanguage.ZH) }
        Spacer(Modifier.height(8.dp))
        LanguageOption(
            title = s.languageEn,
            subtitle = "English (United States)",
            selected = current == AppLanguage.EN
        ) { onPick(AppLanguage.EN) }
        Spacer(Modifier.height(16.dp))
        GlassButton(s.cancel, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun LanguageOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(16.dp))
            .background(
                if (selected) primary.copy(alpha = 0.14f) else textColor.copy(alpha = 0.04f)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.Medium,
                color = if (selected) primary else textColor.copy(alpha = 0.9f))
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.5.sp, color = textColor.copy(alpha = 0.45f))
        }
        if (selected) {
            Icon(Icons.Default.Check, null, tint = primary, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun AuthorRow(
    name: String,
    role: String,
    badge: String,
    gradient: List<Color>,
    profileHint: String,
    onClick: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            Text(badge, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textColor)
            Spacer(Modifier.height(2.dp))
            Text(role, fontSize = 12.sp, color = textColor.copy(alpha = 0.55f))
            Spacer(Modifier.height(2.dp))
            Text("$profileHint ↗", fontSize = 11.sp, color = primary.copy(alpha = 0.85f))
        }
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
        PopupEnter {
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
    
        }}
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
    val s = LocalStrings.current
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
                Text(s.newVersionTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor)
                Spacer(Modifier.height(2.dp))
                Text(
                    "v${result.currentVersion} → v${result.latestVersion}",
                    fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(s.whatsNew, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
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
                ReleaseNotes(result.notes.ifBlank { s.defaultReleaseNotes })
            }
        }

        Spacer(Modifier.height(18.dp))
        GlassButton(
            text = s.downloadUpdate,
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            accent = true
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton(s.viewRelease, onClick = onOpenPage, modifier = Modifier.weight(1f))
            GlassButton(s.remindLater, onClick = onDismiss, modifier = Modifier.weight(1f))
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

/** 画质档位选择：与首启自检用同一套文案，确保两处说法一致 */
@Composable
internal fun LevelDialog(
    current: GlassLevel,
    onPick: (GlassLevel) -> Unit,
    onRerun: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        PopupEnter {
            GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(28.dp), elevation = 26.dp) {
                LevelDialogContent(current, onPick, onRerun, onDismiss)
            }
        }
    }
}

@Composable
internal fun LevelDialogContent(
    current: GlassLevel,
    onPick: (GlassLevel) -> Unit,
    onRerun: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val textColor = MaterialTheme.colorScheme.onSurface
    Column(Modifier.padding(20.dp)) {
        Text(s.perfSettingTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor)
        Spacer(Modifier.height(12.dp))
        LevelRow(s.perfRich, s.perfRichDesc, current == GlassLevel.RICH) { onPick(GlassLevel.RICH) }
        Spacer(Modifier.height(8.dp))
        LevelRow(s.perfBalanced, s.perfBalancedDesc, current == GlassLevel.BALANCED) { onPick(GlassLevel.BALANCED) }
        Spacer(Modifier.height(8.dp))
        LevelRow(s.perfSmooth, s.perfSmoothDesc, current == GlassLevel.SMOOTH) { onPick(GlassLevel.SMOOTH) }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                .clickable { onRerun() }.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(s.perfRerun, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(4.dp))
        GlassButton(s.cancel, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun LevelRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SquircleShape(16.dp))
            .background(if (selected) primary.copy(alpha = 0.14f) else textColor.copy(alpha = 0.04f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.Medium,
                color = if (selected) primary else textColor.copy(alpha = 0.9f))
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, lineHeight = 16.sp, color = textColor.copy(alpha = 0.45f))
        }
        if (selected) {
            Icon(Icons.Default.Check, null, tint = primary, modifier = Modifier.size(19.dp))
        }
    }
}
