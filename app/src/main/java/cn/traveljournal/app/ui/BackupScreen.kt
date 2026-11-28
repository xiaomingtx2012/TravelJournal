package cn.traveljournal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.traveljournal.app.data.*
import cn.traveljournal.app.ui.glass.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * WebDAV 备份页：支持坚果云、Nextcloud、群晖等标准 WebDAV 服务。
 * 备份为完整 JSON；恢复采用「按 id 取更新时间较新者」的合并策略，不会误删本机记录。
 */
@Composable
fun BackupScreen(repo: TripRepository, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var cfg by remember { mutableStateOf(WebDavStore.load(ctx)) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var working by remember { mutableStateOf(false) }
    var actionResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var autoDaily by remember { mutableStateOf(WebDavStore.isAutoDaily(ctx)) }
    var lastAt by remember { mutableStateOf(WebDavStore.lastBackupAt(ctx)) }
    var lastName by remember { mutableStateOf(WebDavStore.lastBackupName(ctx)) }

    var showPicker by remember { mutableStateOf(false) }
    var remoteList by remember { mutableStateOf<List<RemoteBackup>?>(null) }
    var loadingList by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<String?>(null) }

    fun persist() = WebDavStore.save(ctx, cfg)

    BackupScreenUi(
        cfg = cfg,
        onCfgChange = { cfg = it },
        onBack = onBack,
        testing = testing,
        testResult = testResult,
        working = working,
        actionResult = actionResult,
        autoDaily = autoDaily,
        onAutoDailyChange = {
            autoDaily = it
            WebDavStore.setAutoDaily(ctx, it)
            if (it) persist()
        },
        lastAt = lastAt,
        lastName = lastName,
        onTest = {
            if (!cfg.isReady) {
                testResult = false to "请先填写服务器、账号和密码"
            } else {
                testing = true
                testResult = null
                scope.launch {
                    persist()
                    val r = WebDavClient.test(cfg)
                    testing = false
                    testResult = r.fold({ true to it }, { false to (it.message ?: "连接失败") })
                }
            }
        },
        onSave = {
            persist()
            actionResult = true to "配置已保存"
        },
        onBackup = {
            if (!cfg.isReady) {
                actionResult = false to "请先填写并保存 WebDAV 配置"
            } else {
                persist()
                working = true
                actionResult = null
                scope.launch {
                    val r = BackupService.backup(repo, cfg)
                    working = false
                    r.fold(
                        { (name, count) ->
                            val now = System.currentTimeMillis()
                            WebDavStore.noteBackup(ctx, now, name)
                            lastAt = now
                            lastName = name
                            actionResult = true to "已备份 $count 条行程（$name）"
                        },
                        { actionResult = false to (it.message ?: "备份失败") }
                    )
                }
            }
        },
        onRestore = {
            if (!cfg.isReady) {
                actionResult = false to "请先填写并保存 WebDAV 配置"
            } else {
                persist()
                showPicker = true
                loadingList = true
                remoteList = null
                listError = null
                scope.launch {
                    val r = WebDavClient.list(cfg)
                    loadingList = false
                    r.fold({ remoteList = it }, { listError = it.message ?: "读取失败" })
                }
            }
        }
    )

    if (showPicker) {
        RestoreDialog(
            loading = loadingList,
            error = listError,
            files = remoteList,
            onDismiss = { showPicker = false },
            onPick = { file ->
                showPicker = false
                working = true
                actionResult = null
                scope.launch {
                    val r = BackupService.restore(repo, cfg, file.name)
                    working = false
                    r.fold(
                        { count -> actionResult = true to "恢复完成，当前共 $count 条行程" },
                        { actionResult = false to (it.message ?: "恢复失败") }
                    )
                }
            }
        )
    }
}

/** 纯展示层，便于 UI 快照测试 */
@Composable
internal fun BackupScreenUi(
    cfg: WebDavConfig,
    onCfgChange: (WebDavConfig) -> Unit,
    onBack: () -> Unit,
    testing: Boolean,
    testResult: Pair<Boolean, String>?,
    working: Boolean,
    actionResult: Pair<Boolean, String>?,
    autoDaily: Boolean,
    onAutoDailyChange: (Boolean) -> Unit,
    lastAt: Long,
    lastName: String?,
    onTest: () -> Unit,
    onSave: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.Default.ArrowBack, "返回", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("备份与同步", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = textColor)
        }

        Spacer(Modifier.height(16.dp))
        LiquidTitle("WebDAV 备份", "坚果云 · Nextcloud · 群晖 都能用")
        Spacer(Modifier.height(16.dp))

        /* ---------- 连接配置 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("服务器", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                DavField(
                    "服务器地址", cfg.server, { onCfgChange(cfg.copy(server = it)) },
                    "https://dav.jianguoyun.com/dav/", KeyboardType.Uri
                )
                DavField("账号", cfg.user, { onCfgChange(cfg.copy(user = it)) }, "邮箱地址", KeyboardType.Email)
                DavField(
                    "密码", cfg.password, { onCfgChange(cfg.copy(password = it)) },
                    "应用密码（非登录密码）", KeyboardType.Password, isPassword = true
                )
                DavField(
                    "远程目录", cfg.folder, { onCfgChange(cfg.copy(folder = it)) },
                    "TravelJournal", KeyboardType.Text
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        text = "测试连接",
                        onClick = onTest,
                        modifier = Modifier.weight(1f),
                        loading = testing,
                        enabled = !testing && !working
                    )
                    GlassButton(
                        text = "保存",
                        onClick = onSave,
                        modifier = Modifier.weight(1f)
                    )
                }

                testResult?.let { (ok, msg) -> StatusLine(ok, msg) }
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 备份操作 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("数据备份", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (lastAt > 0) "上次 ${formatTime(lastAt)}" else "尚未备份",
                        fontSize = 12.sp,
                        color = textColor.copy(alpha = 0.5f)
                    )
                }

                Spacer(Modifier.height(14.dp))
                GlassButton(
                    text = "立即备份到云端",
                    onClick = onBackup,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Default.Refresh,
                    loading = working,
                    enabled = !working,
                    accent = true
                )

                Spacer(Modifier.height(10.dp))
                GlassButton(
                    text = "从云端恢复",
                    onClick = onRestore,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !working
                )

                if (lastName != null && lastAt > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "最近一次：$lastName",
                        fontSize = 11.5.sp,
                        color = textColor.copy(alpha = 0.42f)
                    )
                }

                actionResult?.let { (ok, msg) ->
                    Spacer(Modifier.height(12.dp))
                    StatusLine(ok, msg)
                }

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("每天自动备份", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            color = textColor.copy(alpha = 0.9f))
                        Spacer(Modifier.height(2.dp))
                        Text("每次打开应用检查，超过 24 小时自动上传一份",
                            fontSize = 11.5.sp, color = textColor.copy(alpha = 0.45f))
                    }
                    Switch(
                        checked = autoDaily,
                        onCheckedChange = onAutoDailyChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = primary
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        /* ---------- 说明 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("怎么填", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                Spacer(Modifier.height(8.dp))
                Text(
                    "坚果云：服务器填 https://dav.jianguoyun.com/dav/ ，账号是登录邮箱。" +
                        "密码要到「账户信息 → 安全选项 → 添加应用」生成第三方应用密码，用登录密码会返回 401。\n\n" +
                        "Nextcloud：通常是 https://你的域名/remote.php/dav/files/用户名/ 。\n\n" +
                        "群晖：套件中心装 WebDAV Server，地址形如 http://你的IP:5005/ 。\n\n" +
                        "备份为明文 JSON，含全部行程。目录不存在会自动创建；每份文件带时间戳，可回退到任一历史版本。",
                    fontSize = 12.5.sp,
                    lineHeight = 20.sp,
                    color = textColor.copy(alpha = 0.62f)
                )
            }
        }

        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun DavField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    isPassword: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = MaterialTheme.colorScheme.onSurface.copy(0.3f)) },
        singleLine = true,
        shape = SquircleShape(16.dp),
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) PasswordVisualTransformation()
        else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun StatusLine(ok: Boolean, msg: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 5.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(if (ok) Color(0xFF30B85C) else Color(0xFFFF453A))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            msg,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = if (ok) Color(0xFF2A9E4F) else Color(0xFFD93A2F)
        )
    }
}

/** 云端备份列表，选中即恢复 */
@Composable
internal fun RestoreDialog(
    loading: Boolean,
    error: String?,
    files: List<RemoteBackup>?,
    onDismiss: () -> Unit,
    onPick: (RemoteBackup) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
            shape = SquircleShape(30.dp),
            elevation = 26.dp
        ) {
            RestoreDialogContent(
                loading = loading, error = error, files = files,
                onDismiss = onDismiss, onPick = onPick
            )
        }
    }
}

@Composable
internal fun RestoreDialogContent(
    loading: Boolean,
    error: String?,
    files: List<RemoteBackup>?,
    onDismiss: () -> Unit,
    onPick: (RemoteBackup) -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Column(Modifier.padding(20.dp)) {
        Text("选择要恢复的备份", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor)
        Spacer(Modifier.height(4.dp))
        Text("恢复会与本地行程合并，不会删除本机已有记录",
            fontSize = 11.5.sp, color = textColor.copy(alpha = 0.5f))

        Spacer(Modifier.height(16.dp))

        when {
            loading -> Box(
                Modifier.fillMaxWidth().height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.5.dp)
            }
            error != null -> Box(Modifier.fillMaxWidth().padding(vertical = 20.dp)) {
                Text(error, fontSize = 12.5.sp, color = Color(0xFFD93A2F), lineHeight = 19.sp)
            }
            files.isNullOrEmpty() -> Box(Modifier.fillMaxWidth().padding(vertical = 20.dp)) {
                Text("云端还没有备份文件，先点「立即备份到云端」",
                    fontSize = 12.5.sp, color = textColor.copy(alpha = 0.55f), lineHeight = 19.sp)
            }
            else -> Column(
                Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                files.forEachIndexed { index, f ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .height(1.dp)
                                .background(textColor.copy(alpha = 0.07f))
                        )
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(SquircleShape(14.dp))
                            .clickable { onPick(f) }
                            .padding(horizontal = 12.dp, vertical = 11.dp)
                    ) {
                        Text(f.name, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                            color = textColor.copy(alpha = 0.9f))
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${formatSize(f.size)} · ${formatTime(f.modified)}",
                            fontSize = 11.5.sp, color = textColor.copy(alpha = 0.45f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassButton("取消", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

private fun formatTime(ts: Long): String =
    if (ts <= 0) "—"
    else SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    bytes >= 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
