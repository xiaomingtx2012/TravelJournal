package cn.traveljournal.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.traveljournal.app.data.PhotoStore
import cn.traveljournal.app.ui.glass.SquircleShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 从本地路径异步解码缩略图，避免主线程读盘 */
@Composable
fun rememberPhotoBitmap(path: String, target: Int): Bitmap? {
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = path, key2 = target) {
        value = withContext(Dispatchers.IO) { PhotoStore.thumbnail(path, target) }
    }
    return bmp
}

/** 方形照片缩略图，右上角可带一个删除按钮 */
@Composable
fun PhotoThumb(
    path: String,
    size: Dp = 84.dp,
    corner: Dp = 16.dp,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val bmp = rememberPhotoBitmap(path, (size.value * 3).toInt())
    Box(
        Modifier
            .size(size)
            .clip(SquircleShape(corner))
            .background(Color.White.copy(alpha = 0.18f))
            .clickable { onOpen() }
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (onDelete != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.46f))
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
    }
}

/** 全屏看图：保持比例、黑底、点击空白关闭 */
@Composable
fun PhotoViewer(path: String, onDismiss: () -> Unit) {
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) { PhotoStore.preview(path) }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss)
        ) {
            bmp?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}
