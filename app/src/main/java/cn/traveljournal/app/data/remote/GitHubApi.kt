package cn.traveljournal.app.data.remote

import cn.traveljournal.app.BuildConfig
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/** GitHub Release 资产（我们只关心 APK） */
data class GitHubAsset(
    val name: String,
    @SerializedName("browser_download_url") val downloadUrl: String,
    val size: Long
)

data class GitHubRelease(
    @SerializedName("tag_name") val tagName: String,
    val name: String?,
    val body: String?,
    @SerializedName("html_url") val htmlUrl: String,
    @SerializedName("published_at") val publishedAt: String?,
    @SerializedName("prerelease") val prerelease: Boolean = false,
    val assets: List<GitHubAsset>? = null
)

interface GitHubApi {
    /**
     * 最近的若干个 Release，按发布时间倒序，**包含预发布**。
     * 只有这样才能在「手动检查更新」时看到 beta；用 /releases/latest 会永远跳过 beta。
     * 仓库不存在或无 Release 时返回空列表。
     */
    @GET("repos/xiaomingtx2012/TravelJournal/releases")
    suspend fun releases(@Query("per_page") perPage: Int = 8): List<GitHubRelease>
}

/**
 * GitHub 版本检查器。
 * 走 api.github.com（限制 60 次/小时/IP），因此结果缓存 6 小时，避免频繁请求。
 */
object UpdateChecker {

    private const val CACHE_MS = 6 * 60 * 60 * 1000L

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        // GitHub API 强制要求 User-Agent
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "TravelJournal-Android/${BuildConfig.VERSION_NAME}")
                    .header("Accept", "application/vnd.github+json")
                    .build()
            )
        }
        .build()

    private val api: GitHubApi = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GitHubApi::class.java)

    data class Result(
        val latestVersion: String,
        val currentVersion: String,
        val hasUpdate: Boolean,
        val notes: String,
        val pageUrl: String,
        val apkUrl: String?
    )

    /**
     * 检查更新。
     * @param force 为 true 时忽略缓存（用户手动点「检查更新」）
     * @return null 表示网络失败
     */
    suspend fun check(force: Boolean = false): Result? = withContext(Dispatchers.IO) {
        runCatching {
            val current = BuildConfig.VERSION_NAME
            // 预发布版（beta）不主动推给正式版用户；用户手动点「检查更新」或自己就在 beta 通道时才提示
            val allowPrerelease = force || isPrerelease(current)
            val all = api.releases().filter { it.tagName.isNotBlank() }
            val r = pickRelease(all, allowPrerelease) ?: return@runCatching null

            val latest = r.tagName.removePrefix("v").removePrefix("V").trim()
            Result(
                latestVersion = latest,
                currentVersion = current,
                hasUpdate = compareVersion(latest, current) > 0,
                notes = (r.body ?: "").trim(),
                pageUrl = r.htmlUrl,
                apkUrl = r.assets?.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }?.downloadUrl
            )
        }.getOrNull()
    }

    /**
     * 从 releases 列表里挑出用于比较的那一版。
     * @param allowPrerelease 允许 beta 时取最新一条（可能就是 beta），否则取最新一条正式版
     */
    internal fun pickRelease(all: List<GitHubRelease>, allowPrerelease: Boolean): GitHubRelease? =
        if (allowPrerelease) all.firstOrNull() else all.firstOrNull { !it.prerelease }

    /** 语义化版本比较：2.1.0 > 2.0.10 判定正确（逐段数值比较） */
    fun compareVersion(a: String, b: String): Int {
        fun parts(s: String) = s.split('.', '-', '+')
            .mapNotNull { chunk -> chunk.takeWhile { it.isDigit() }.toIntOrNull() }
        val pa = parts(a)
        val pb = parts(b)
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        // 主版本号相同：正式版高于同名预发布版（2.1.1 > 2.1.1-beta）
        val preA = isPrerelease(a)
        val preB = isPrerelease(b)
        if (preA != preB) return if (preA) -1 else 1
        return 0
    }

    private fun isPrerelease(v: String): Boolean {
        val s = v.lowercase()
        return s.contains("-alpha") || s.contains("-beta") || s.contains("-rc") || s.contains("beta")
    }

    val cacheExpired: (Long, Long) -> Boolean = { last, now -> now - last > CACHE_MS }
}
