package cn.traveljournal.app.data

import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.i18n.tr
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 备份文件的 JSON 结构（带版本号便于以后升级格式） */
data class BackupFile(
    val version: Int = 1,
    val app: String = "TravelJournal",
    val deviceId: String = "",
    val exportedAt: Long = 0L,
    val trips: List<TripEntity>? = emptyList()
)

object BackupService {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    /** 文件名带时间戳，便于在 WebDAV 端保留多份历史 */
    fun newFileName(now: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))
        return "traveljournal-$stamp.json"
    }

    /** 上传当前全部行程，返回 (文件名, 条数) */
    suspend fun backup(repo: TripRepository, cfg: WebDavConfig): Result<Pair<String, Int>> {
        val trips = repo.allTrips()
        val payload = BackupFile(
            deviceId = repo.deviceId,
            exportedAt = System.currentTimeMillis(),
            trips = trips
        )
        val name = newFileName()
        return WebDavClient.upload(cfg, name, gson.toJson(payload))
            .map { name to trips.size }
    }

    /** 下载并合并到本地：同 id 取 updatedAt 较新的一份，不会删掉本机已有行程 */
    suspend fun restore(repo: TripRepository, cfg: WebDavConfig, name: String): Result<Int> {
        val text = WebDavClient.download(cfg, name).getOrElse { return Result.failure(it) }
        val parsed = runCatching { gson.fromJson(text, BackupFile::class.java) }.getOrNull()
            ?: return Result.failure(IllegalStateException(tr("备份文件格式不正确", "The backup file is not valid JSON")))
        if (parsed.trips.isNullOrEmpty()) {
            return Result.failure(IllegalStateException(tr("备份中没有行程记录", "The backup contains no trips")))
        }
        // 旧版本备份缺少起降时刻等字段，先补齐再合并
        val clean = TripJson.sanitize(parsed.trips.orEmpty())
        if (clean.isEmpty()) {
            return Result.failure(IllegalStateException(tr("备份中没有可用的行程", "The backup contains no usable trips")))
        }
        return runCatching { repo.mergeIncoming(clean) }
    }

    /** 读取备份里的条数与导出时间，用于恢复前的确认提示 */
    fun inspect(json: String): Pair<Int, Long>? = runCatching {
        val f = gson.fromJson(json, BackupFile::class.java) ?: return null
        (f.trips?.size ?: 0) to f.exportedAt
    }.getOrNull()
}
