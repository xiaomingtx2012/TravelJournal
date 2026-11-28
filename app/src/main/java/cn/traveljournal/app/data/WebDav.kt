package cn.traveljournal.app.data

import android.content.Context
import cn.traveljournal.app.ui.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/** WebDAV 连接配置 */
data class WebDavConfig(
    val server: String = "",
    val user: String = "",
    val password: String = "",
    val folder: String = "TravelJournal"
) {
    val isReady: Boolean
        get() = server.isNotBlank() && user.isNotBlank() && password.isNotBlank()

    private val base: String
        get() = server.trim().trimEnd('/')

    /** 规范化目录：始终以 / 开头与结尾 */
    val dirPath: String
        get() {
            val f = folder.trim().trim('/')
            return if (f.isEmpty()) "/" else "/$f/"
        }

    val dirUrl: String get() = base + dirPath
    fun fileUrl(name: String): String = base + dirPath + name
}

/** 远端的一个备份文件 */
data class RemoteBackup(
    val name: String,
    val size: Long,
    val modified: Long
)

/** 配置读写：密码经 Keystore 加密后落盘 */
object WebDavStore {
    private const val NAME = "traveljournal_webdav"
    private const val KEY_SERVER = "server"
    private const val KEY_USER = "user"
    private const val KEY_PASS = "pass_enc"
    private const val KEY_FOLDER = "folder"
    private const val KEY_AUTO = "auto_daily"
    private const val KEY_LAST_AT = "last_backup_at"
    private const val KEY_LAST_NAME = "last_backup_name"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun load(ctx: Context): WebDavConfig {
        val p = sp(ctx)
        val encrypted = p.getString(KEY_PASS, null)
        return WebDavConfig(
            server = p.getString(KEY_SERVER, "") ?: "",
            user = p.getString(KEY_USER, "") ?: "",
            password = encrypted?.let { SecretBox.decrypt(it) } ?: "",
            folder = p.getString(KEY_FOLDER, "TravelJournal") ?: "TravelJournal"
        )
    }

    fun save(ctx: Context, cfg: WebDavConfig) {
        val editor = sp(ctx).edit()
        editor.putString(KEY_SERVER, cfg.server)
        editor.putString(KEY_USER, cfg.user)
        editor.putString(KEY_FOLDER, cfg.folder)
        SecretBox.encrypt(cfg.password)?.let { editor.putString(KEY_PASS, it) }
        editor.apply()
    }

    fun clear(ctx: Context) {
        sp(ctx).edit()
            .remove(KEY_SERVER).remove(KEY_USER).remove(KEY_PASS)
            .remove(KEY_LAST_AT).remove(KEY_LAST_NAME)
            .apply()
    }

    fun isAutoDaily(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_AUTO, false)
    fun setAutoDaily(ctx: Context, on: Boolean) =
        sp(ctx).edit().putBoolean(KEY_AUTO, on).apply()

    fun lastBackupAt(ctx: Context): Long = sp(ctx).getLong(KEY_LAST_AT, 0L)
    fun lastBackupName(ctx: Context): String? = sp(ctx).getString(KEY_LAST_NAME, null)

    fun noteBackup(ctx: Context, at: Long, name: String) {
        sp(ctx).edit().putLong(KEY_LAST_AT, at).putString(KEY_LAST_NAME, name).apply()
    }
}

/**
 * 极简 WebDAV 客户端，只实现备份需要的四个动作：
 * PROPFIND 探测/列举、MKCOL 建目录、PUT 上传、GET 下载。
 */
object WebDavClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(40, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val xmlType = "application/xml; charset=utf-8".toMediaType()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private const val PROPFIND_BODY =
        """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:"><d:prop>
<d:getcontentlength/><d:getlastmodified/><d:resourcetype/>
</d:prop></d:propfind>"""

    private fun auth(cfg: WebDavConfig) =
        Credentials.basic(cfg.user, cfg.password, Charsets.UTF_8)

    /** 把 HTTP 状态码翻译成看得懂的话 */
    private fun humanError(code: Int, action: String): String = when (code) {
        401 -> tr(
            "用户名或密码错误（请用坚果云的「应用密码」，不是登录密码）",
            "Wrong username or password (use the app password, not your login password)"
        )
        403 -> tr("没有访问权限，请检查账号对该目录的授权",
            "Access denied — check that this account may write to that folder")
        404 -> tr("路径不存在：$action", "Path not found: $action")
        405 -> tr("服务器不支持该操作（可能不是 WebDAV 地址）",
            "The server does not support this operation (is this really a WebDAV URL?)")
        409 -> tr("目录缺失（409）", "Folder missing (409)")
        507 -> tr("云端空间不足", "Not enough space in the cloud")
        in 500..599 -> tr("服务器内部错误（$code）", "Server error ($code)")
        else -> tr("请求失败（HTTP $code）", "Request failed (HTTP $code)")
    }

    /** 连接测试：探测目录，不存在则尝试创建 */
    suspend fun test(cfg: WebDavConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(cfg.dirUrl)
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(xmlType))
                .header("Depth", "0")
                .header("Authorization", auth(cfg))
                .build()

            client.newCall(req).execute().use { resp ->
                when {
                    resp.isSuccessful -> tr("连接成功，目录已就绪", "Connected, folder is ready")
                    resp.code == 404 -> {
                        ensureFolder(cfg)
                        tr("连接成功，已自动创建目录 ${cfg.dirPath}", "Connected, created folder ${cfg.dirPath}")
                    }
                    else -> error(humanError(resp.code, cfg.dirPath))
                }
            }
        }
    }

    /** 逐级创建目录，忽略"已存在" */
    private fun ensureFolder(cfg: WebDavConfig) {
        val segments = cfg.dirPath.trim('/').split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return
        var current = ""
        for (seg in segments) {
            current += "/$seg"
            val req = Request.Builder()
                .url(cfg.server.trim().trimEnd('/') + current)
                .method("MKCOL", null)
                .header("Authorization", auth(cfg))
                .build()
            runCatching { client.newCall(req).execute().use { } }
        }
    }

    /** 列出目录里的备份文件，按时间倒序 */
    suspend fun list(cfg: WebDavConfig): Result<List<RemoteBackup>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(cfg.dirUrl)
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(xmlType))
                .header("Depth", "1")
                .header("Authorization", auth(cfg))
                .build()

            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(humanError(resp.code, cfg.dirPath))
                parseList(text)
            }
        }
    }

    /** 上传备份文件，目录不存在会自动创建后重试一次 */
    suspend fun upload(cfg: WebDavConfig, name: String, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                fun put(): Int {
                    val req = Request.Builder()
                        .url(cfg.fileUrl(name))
                        .put(content.toRequestBody(jsonType))
                        .header("Authorization", auth(cfg))
                        .build()
                    return client.newCall(req).execute().use { it.code }
                }

                var code = put()
                if (code == 404 || code == 409) {
                    ensureFolder(cfg)
                    code = put()
                }
                if (code !in 200..299) error(humanError(code, cfg.fileUrl(name)))
            }
        }

    /** 下载指定备份文件 */
    suspend fun download(cfg: WebDavConfig, name: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(cfg.fileUrl(name))
                    .get()
                    .header("Authorization", auth(cfg))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error(humanError(resp.code, name))
                    resp.body?.string() ?: error(tr("服务器返回空内容", "The server returned an empty response"))
                }
            }
        }

    /* ---------- 解析 PROPFIND 响应 ---------- */

    private fun parseList(xml: String): List<RemoteBackup> {
        val out = mutableListOf<RemoteBackup>()
        val responseRegex = Regex(
            "<(?:[\\w.-]+:)?response[^>]*>(.*?)</(?:[\\w.-]+:)?response>",
            RegexOption.DOT_MATCHES_ALL
        )
        val hrefRegex = Regex("<(?:[\\w.-]+:)?href[^>]*>(.*?)</(?:[\\w.-]+:)?href>", RegexOption.DOT_MATCHES_ALL)
        val sizeRegex = Regex("<(?:[\\w.-]+:)?getcontentlength[^>]*>(\\d+)</")
        val modRegex = Regex("<(?:[\\w.-]+:)?getlastmodified[^>]*>(.*?)</", RegexOption.DOT_MATCHES_ALL)

        for (m in responseRegex.findAll(xml)) {
            val block = m.groupValues[1]
            val href = hrefRegex.find(block)?.groupValues?.get(1)?.trim() ?: continue
            val decoded = runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
            val name = decoded.trimEnd('/').substringAfterLast('/')
            if (!name.endsWith(".json", ignoreCase = true)) continue
            val size = sizeRegex.find(block)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val modified = modRegex.find(block)?.groupValues?.get(1)
                ?.let { parseHttpDate(it.trim()) } ?: 0L
            out.add(RemoteBackup(name, size, modified))
        }
        return out.sortedByDescending { it.modified }
    }

    private fun parseHttpDate(s: String): Long = runCatching {
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).parse(s)?.time ?: 0L
    }.getOrDefault(0L)
}
