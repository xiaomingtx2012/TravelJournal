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
import cn.traveljournal.app.ui.i18n.LocalStrings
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
    val s = LocalStrings.current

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
                testResult = false to s.needFields
            } else {
                testing = true
                testResult = null
                scope.launch {
                    persist()
                    val r = WebDavClient.test(cfg)
                    testing = false
                    testResult = r.fold({ true to it }, { false to (it.message ?: s.connectFailed) })
                }
            }
        },
        onSave = {
            persist()
            actionResult = true to s.configSaved
        },
        onBackup = {
            if (!cfg.isReady) {
                actionResult = false to s.saveConfigFirst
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
                            actionResult = true to s.backedUp(count, name)
                        },
                        { actionResult = false to (it.message ?: s.backupFailed) }
                    )
                }
            }
        },
        onRestore = {
            if (!cfg.isReady) {
                actionResult = false to s.saveConfigFirst
            } else {
                persist()
                showPicker = true
                loadingList = true
                remoteList = null
                listError = null
                scope.launch {
                    val r = WebDavClient.list(cfg)
                    loadingList = false
                    r.fold({ remoteList = it }, { listError = it.message ?: s.readFailed })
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
                        { count -> actionResult = true to s.restoreDone(count) },
                        { actionResult = false to (it.message ?: s.restoreFailed) }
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
    val s = LocalStrings.current

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.Default.ArrowBack, s.back, onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(s.backupPageTitle, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = textColor)
        }

        Spacer(Modifier.height(16.dp))
        LiquidTitle(s.davTitle, s.davSubtitle)
        Spacer(Modifier.height(16.dp))

        /* ---------- 连接配置 ---------- */
        GlassCard(Modifier.fillMaxWidth(), shape = SquircleShape(26.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s.serverSection, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                DavField(
                    s.serverUrl, cfg.server, { onCfgChange(cfg.copy(server = it)) },
                    "https://dav.jianguoyun.com/dav/", KeyboardType.Uri
                )
                DavField(s.account, cfg.user, { onCfgChange(cfg.copy(user = it)) }, s.emailHint, KeyboardType.Email)
                DavField(
                    s.password, cfg.password, { onCfgChange(cfg.copy(password = it)) },
                    s.appPasswordHint, KeyboardType.Password, isPassword = true
                )
                DavField(
                    s.remoteFolder, cfg.folder, { onCfgChange(cfg.copy(folder = it)) },
                    "TravelJournal", KeyboardType.Text
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        text = s.testConnection,
                        onClick = onTest,
                        modifier = Modifier.weight(1f),
                        loading = testing,
                        enabled = !testing && !working
                    )
                    GlassButton(
                        text = s.save,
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
                    Text(s.dataBackup, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (lastAt > 0) s.lastTime(formatTime(lastAt)) else s.notBackedUp,
                        fontSize = 12.sp,
                        color = textColor.copy(alpha = 0.5f)
                    )
                }

                Spacer(Modifier.height(14.dp))
                GlassButton(
                    text = s.backupNow,
                    onClick = onBackup,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Default.Refresh,
                    loading = working,
                    enabled = !working,
                    accent = true
                )

                Spacer(Modifier.height(10.dp))
                GlassButton(
                    text = s.restoreFromCloud,
                    onClick = onRestore,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !working
                )

                if (lastName != null && lastAt > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        s.latestFile(lastName.orEmpty()),
                        fontSize = 11.5.sp,
                        color = textColor.copy(alpha = 0.42f)
                    )
                }

                actionResult?.let { (ok, msg) ->
                    Spacer(Modifier.height(12.dp))
                    StatusLine(ok, msg)
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    s.photoBackupNote,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = textColor.copy(alpha = 0.4f)
                )

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.autoDaily, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            color = textColor.copy(alpha = 0.9f))
                        Spacer(Modifier.height(2.dp))
                        Text(s.autoDailySubtitle,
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
                Text(s.setupGuide, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                Spacer(Modifier.height(8.dp))
                Text(
                    s.setupGuideBody,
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
        PopupEnter {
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
    
        }}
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
    val s = LocalStrings.current
    Column(Modifier.padding(20.dp)) {
        Text(s.restorePickTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor)
        Spacer(Modifier.height(4.dp))
        Text(s.restoreMergeHint,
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
                Text(s.noBackups,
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
        GlassButton(s.cancel, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

private fun formatTime(ts: Long): String =
    if (ts <= 0) "—"
    else SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    bytes >= 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
