package cn.traveljournal.app.data

import android.content.Context
import android.net.Uri
import cn.traveljournal.app.ui.i18n.tr
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 识别出来的文字行（按版面从上到下） */
data class RecognizedText(val lines: List<String>) {
    val fullText: String get() = lines.joinToString("\n")
}

/**
 * 端侧票面文字识别。
 *
 * 用 ML Kit 内置的中文模型（随 APK 打包），全程在本机跑：不联网、不上传图片。
 * 识别完把文字行交给 [TicketParser] 解析，这里只负责「图 → 文字」。
 */
object TicketOcr {

    private val recognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    /** 识别相册里的一张图。调用方负责在 IO/Default 线程之外处理结果。 */
    suspend fun recognize(context: Context, uri: Uri): Result<RecognizedText> = withContext(Dispatchers.Default) {
        runCatching {
            val bitmap = PhotoStore.decodeUri(context.applicationContext, uri, 2048)
                ?: error(tr("读取图片失败，换一张试试", "Couldn't read that image, try another one"))
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                val text = suspendCancellableCoroutine<Text> { cont ->
                    recognizer.process(image)
                        .addOnSuccessListener { cont.resume(it) }
                        .addOnFailureListener { cont.resumeWithException(it) }
                }
                // 按纵坐标排一下：同一个块里的行天然有序，但左右分栏的块会被 ML Kit 拆开
                val lines = mutableListOf<Pair<Int, String>>()
                for (block in text.textBlocks) {
                    for (line in block.lines) {
                        val s = line.text.trim()
                        if (s.isNotEmpty()) lines += (line.boundingBox?.top ?: 0) to s
                    }
                }
                RecognizedText(lines.sortedBy { it.first }.map { it.second })
            } finally {
                bitmap.recycle()
            }
        }
    }
}
