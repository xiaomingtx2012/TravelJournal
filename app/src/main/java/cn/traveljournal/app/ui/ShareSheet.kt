package cn.traveljournal.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.glass.GlassButton
import cn.traveljournal.app.ui.glass.LocalSolidGlass
import cn.traveljournal.app.ui.glass.PopupEnter
import cn.traveljournal.app.ui.glass.GlassCard
import cn.traveljournal.app.ui.glass.SquircleShape
import cn.traveljournal.app.ui.i18n.LocalStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 分享面板：先选样式，实时预览，再分享 */
@Composable
fun ShareSheet(trips: List<TripEntity>, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()

    var style by remember { mutableStateOf(ShareStyle.OCEAN) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var generating by remember { mutableStateOf(false) }

    LaunchedEffect(style, trips.size) {
        preview = withContext(Dispatchers.IO) {
            runCatching { ShareCard.render(ctx, trips, s, style, 0.46f) }.getOrNull()
        }
    }

    fun doShare() {
        if (generating) return
        generating = true
        scope.launch {
            val ok = runCatching {
                val bmp = withContext(Dispatchers.IO) { ShareCard.render(ctx, trips, s, style) }
                val file = withContext(Dispatchers.IO) { ShareCard.save(ctx, bmp) }
                val uri = FileProvider.getUriForFile(
                    ctx, "cn.traveljournal.app.fileprovider", file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(Intent.createChooser(intent, s.shareChooser))
            }.isSuccess
            generating = false
            if (!ok) Toast.makeText(ctx, s.shareFailed, Toast.LENGTH_SHORT).show() else onDismiss()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        PopupEnter {
            ShareSheetCard(
                style = style,
                onPickStyle = { style = it },
                preview = preview,
                generating = generating,
                onShare = { doShare() },
                onDismiss = onDismiss
            )
        }
    }
}

/**
 * 面板本体。
 *
 * Dialog 是独立窗口，截图引擎抓不到，所以把内容拆出来单独渲染；
 * 同时把「弹窗玻璃必须不透底」这条约束收在这里——背后是一整屏行程卡片，
 * 半透的玻璃会把两层字叠在一起，看着很花。
 */
@Composable
internal fun ShareSheetCard(
    style: ShareStyle,
    onPickStyle: (ShareStyle) -> Unit,
    preview: Bitmap?,
    generating: Boolean,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val textColor = MaterialTheme.colorScheme.onSurface

    CompositionLocalProvider(LocalSolidGlass provides true) {
        GlassCard(
            Modifier.fillMaxWidth().heightIn(max = 700.dp),
            shape = SquircleShape(28.dp),
            elevation = 26.dp
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            s.shareSheetTitle, fontSize = 17.sp,
                            fontWeight = FontWeight.Bold, color = textColor
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            s.shareStyleHint, fontSize = 11.5.sp,
                            color = textColor.copy(alpha = 0.5f)
                        )
                    }
                    Box(
                        Modifier.size(30.dp).clip(RoundedCornerShape(50))
                            .background(textColor.copy(alpha = 0.07f))
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Close, null, tint = textColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 预览：按 3:4 显示，最大 330dp 高
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                        .clip(SquircleShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (preview != null) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = s.shareCard,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (generating) {
                        Box(
                            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(s.generating, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                ShareStyleRow(current = style, onPick = onPickStyle)

                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    GlassButton(s.cancel, onClick = onDismiss, modifier = Modifier.weight(1f))
                    GlassButton(
                        s.shareAction, onClick = onShare,
                        modifier = Modifier.weight(1.3f), accent = true,
                        enabled = !generating && preview != null
                    )
                }
            }
        }
    }
}

/** 样式选择行，抽出来便于截图预览 */
@Composable
fun ShareStyleRow(
    current: ShareStyle,
    onPick: (ShareStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        ShareStyleChip(ShareStyle.OCEAN, s.styleOcean, current, onPick)
        ShareStyleChip(ShareStyle.MIDNIGHT, s.styleMidnight, current, onPick)
        ShareStyleChip(ShareStyle.PAPER, s.stylePaper, current, onPick)
        ShareStyleChip(ShareStyle.SUNSET, s.styleSunset, current, onPick)
    }
}

@Composable
private fun ShareStyleChip(
    style: ShareStyle,
    name: String,
    current: ShareStyle,
    onPick: (ShareStyle) -> Unit
) {
    val selected = style == current
    val colors = ShareCard.gradient(style)
    val textColor = MaterialTheme.colorScheme.onSurface
    Column(
        Modifier.width(68.dp).clickable { onPick(style) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(68.dp, 48.dp)
                .clip(SquircleShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(colors[0]), Color(colors[1]))))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else textColor.copy(alpha = 0.12f),
                    shape = SquircleShape(14.dp)
                )
        )
        Spacer(Modifier.height(5.dp))
        Text(
            name,
            fontSize = 9.sp,
            maxLines = 1,
            color = if (selected) MaterialTheme.colorScheme.primary
            else textColor.copy(alpha = 0.55f),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
