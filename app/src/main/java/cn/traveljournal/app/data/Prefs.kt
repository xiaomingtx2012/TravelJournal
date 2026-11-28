package cn.traveljournal.app.data

import android.content.Context

/**
 * 轻量本地配置：用户协议同意状态、版本检查缓存。
 * 不保存任何个人信息。
 */
object Prefs {
    private const val NAME = "traveljournal_prefs"

    /** 用户协议版本号，协议内容修订时 +1，会重新要求确认 */
    const val AGREEMENT_VERSION = 1

    private const val KEY_AGREED = "agreed_version"
    private const val KEY_LAST_CHECK = "last_update_check"
    private const val KEY_CACHED_TAG = "cached_latest_tag"
    private const val KEY_CACHED_URL = "cached_release_url"
    private const val KEY_LANGUAGE = "app_language"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** 是否已同意当前版本协议 */
    fun isAgreed(ctx: Context): Boolean =
        sp(ctx).getInt(KEY_AGREED, 0) >= AGREEMENT_VERSION

    fun setAgreed(ctx: Context) {
        sp(ctx).edit().putInt(KEY_AGREED, AGREEMENT_VERSION).apply()
    }

    fun revokeAgreement(ctx: Context) {
        sp(ctx).edit().putInt(KEY_AGREED, 0).apply()
    }

    fun lastCheckAt(ctx: Context): Long = sp(ctx).getLong(KEY_LAST_CHECK, 0L)

    fun cachedLatestTag(ctx: Context): String? = sp(ctx).getString(KEY_CACHED_TAG, null)

    fun cachedReleaseUrl(ctx: Context): String? = sp(ctx).getString(KEY_CACHED_URL, null)

    fun saveCheckResult(ctx: Context, at: Long, tag: String?, url: String?) {
        sp(ctx).edit()
            .putLong(KEY_LAST_CHECK, at)
            .putString(KEY_CACHED_TAG, tag)
            .putString(KEY_CACHED_URL, url)
            .apply()
    }

    /** 界面语言：zh / en，默认简体中文 */
    fun language(ctx: Context): String = sp(ctx).getString(KEY_LANGUAGE, "zh") ?: "zh"

    fun setLanguage(ctx: Context, code: String) {
        sp(ctx).edit().putString(KEY_LANGUAGE, code).apply()
    }
}
