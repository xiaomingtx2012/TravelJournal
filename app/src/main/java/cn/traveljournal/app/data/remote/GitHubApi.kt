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

    /** 语义化版本比较：2.1.0 > 2.0.10、2.1.3-beta2 > 2.1.3-beta、2.1.3 > 2.1.3-beta2 */
    fun compareVersion(a: String, b: String): Int {
        val pa = parseVersion(a)
        val pb = parseVersion(b)
        val n = maxOf(pa.nums.size, pb.nums.size)
        for (i in 0 until n) {
            val x = pa.nums.getOrElse(i) { 0 }
            val y = pb.nums.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        // 主版本相同：正式版 > rc > beta > alpha，同类之间按序号（beta2 > beta1 > beta）
        val ra = prereleaseRank(pa.kind)
        val rb = prereleaseRank(pb.kind)
        if (ra != rb) return ra.compareTo(rb)
        if (pa.preNum != pb.preNum) return pa.preNum.compareTo(pb.preNum)
        // beta2.1 > beta2：预发布还能再打一层小版本
        return pa.preSub.compareTo(pb.preSub)
    }

    private data class Parsed(val nums: List<Int>, val kind: String?, val preNum: Int, val preSub: Int = 0)

    private fun parseVersion(v: String): Parsed {
        val s = v.trim().removePrefix("v").removePrefix("V").lowercase()
        val nums = Regex("""\d+(?:\.\d+)*""").find(s)?.value
            ?.split('.')?.mapNotNull { it.toIntOrNull() } ?: emptyList()
        val kind = Regex("""(alpha|beta|rc)""").find(s)?.value
        // beta2 / beta.2 / beta-2 都认，缺省算第 1 个（beta == beta1）；
        // beta2.1 的小版本号单独取，保证 beta2.1 > beta2
        val m = Regex("""(?:alpha|beta|rc)[.\-_ ]?(\d+)(?:\.(\d+))?""").find(s)
        val preNum = m?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val preSub = m?.groupValues?.get(2)?.toIntOrNull() ?: 0
        return Parsed(nums, kind, preNum, preSub)
    }

    private fun prereleaseRank(kind: String?): Int = when (kind) {
        null -> 3      // 正式版
        "rc" -> 2
        "beta" -> 1
        "alpha" -> 0
        else -> 0
    }

    private fun isPrerelease(v: String): Boolean {
        val s = v.lowercase()
        return s.contains("-alpha") || s.contains("-beta") || s.contains("-rc") || s.contains("beta")
    }

    val cacheExpired: (Long, Long) -> Boolean = { last, now -> now - last > CACHE_MS }
}
