package cn.traveljournal.app.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File

/**
 * 渲染档位。低端芯片跑不动全量模糊和位移转场，这里把"效果强度"抽成三档，
 * 由首启实测 + 用户手选共同决定。
 */
enum class GlassLevel(val code: String) {
    /** 流畅优先：无背景模糊、无噪点、转场只做淡入淡出，阴影压扁 */
    SMOOTH("smooth"),

    /** 默认：轻模糊 + 完整转场 */
    BALANCED("balanced"),

    /** 画质优先：更深的背景模糊、边缘色散、扫光 */
    RICH("rich");

    companion object {
        fun of(code: String?): GlassLevel =
            entries.firstOrNull { it.code == code } ?: BALANCED
    }
}

/** 设备探测结果：用于在实测之外给一个先验判断（避免测试时被其他进程干扰误判） */
data class DeviceProbe(
    val cores: Int,
    val maxFreqMhz: Int,
    val ramMb: Int,
    val sdk: Int,
    val abi: String
) {
    /**
     * 粗粒度算力分：核心数 × 主频 × 架构系数。
     * 只用来给推荐值一个上限，不与实测帧率做加权，避免"参数好但调度差"的机器被高估。
     */
    val score: Int
        get() {
            val arch = when {
                abi.contains("arm64") -> 1.0f
                abi.contains("armeabi") -> 0.62f
                else -> 0.9f
            }
            val freq = if (maxFreqMhz <= 0) 1800 else maxFreqMhz
            val ram = if (ramMb <= 0) 2048 else ramMb
            return (cores * freq / 1000f * arch * (0.55f + (ram / 8192f).coerceAtMost(1f) * 0.45f)).toInt()
        }

    /** 先验上限：参数明显偏弱的机器不允许直接进 RICH */
    val ceiling: GlassLevel
        get() = when {
            cores <= 4 && maxFreqMhz in 1..1700 -> GlassLevel.SMOOTH
            score < 7 -> GlassLevel.BALANCED
            else -> GlassLevel.RICH
        }

    val summary: String
        get() = buildString {
            append("$cores 核")
            if (maxFreqMhz > 0) append(" · ${maxFreqMhz / 1000.0f}".let { it.take(3) }.trimEnd('.') + "GHz")
            if (ramMb > 0) append(" · ${ramMb / 1024}GB")
            append(" · Android $sdk")
        }
}

object PerfProfile {
    private const val NAME = "traveljournal_perf"
    private const val KEY_LEVEL = "glass_level"
    private const val KEY_PROBED_CODE = "probed_version_code"
    private const val KEY_LAST_FPS = "last_measured_fps"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** 用户选定（或首启推荐）的档位；未选过时给 BALANCED */
    fun level(ctx: Context): GlassLevel = GlassLevel.of(sp(ctx).getString(KEY_LEVEL, null))

    fun setLevel(ctx: Context, level: GlassLevel) {
        sp(ctx).edit().putString(KEY_LEVEL, level.code).apply()
    }

    fun lastFps(ctx: Context): Int = sp(ctx).getInt(KEY_LAST_FPS, 0)

    fun setLastFps(ctx: Context, fps: Int) {
        sp(ctx).edit().putInt(KEY_LAST_FPS, fps).apply()
    }

    /**
     * 是否该弹性能测试。只在"装上新版本第一次打开"时弹一次：
     * 记住上次探测过的 versionCode，升级后自然不再相等。
     */
    fun shouldProbe(ctx: Context, versionCode: Int): Boolean =
        sp(ctx).getInt(KEY_PROBED_CODE, 0) != versionCode

    fun markProbed(ctx: Context, versionCode: Int) {
        sp(ctx).edit().putInt(KEY_PROBED_CODE, versionCode).apply()
    }

    fun probeDevice(ctx: Context): DeviceProbe {
        val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)
        val maxFreq = runCatching {
            File("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq")
                .readText().trim().toIntOrNull()?.div(1000) ?: 0
        }.getOrDefault(0).let { if (it in 1..5000) it else readMaxFreqFallback() }
        val ramMb = runCatching {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            (info.totalMem / (1024 * 1024)).toInt()
        }.getOrDefault(0)
        return DeviceProbe(
            cores = cores,
            maxFreqMhz = maxFreq,
            ramMb = ramMb,
            sdk = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        )
    }

    /** 部分机型 cpu0 是关核的小核，频率文件读不到，退而求其次取所有核的最大值 */
    private fun readMaxFreqFallback(): Int {
        var best = 0
        for (i in 0 until 16) {
            val f = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
            if (!f.exists()) continue
            val v = runCatching { f.readText().trim().toInt() }.getOrDefault(0) / 1000
            if (v > best) best = v
        }
        return best
    }

    /** 实测帧率 + 设备先验 → 推荐档位 */
    fun recommend(fps: Int, p95FrameMs: Int, device: DeviceProbe): GlassLevel {
        val byFps = when {
            fps >= 56 && p95FrameMs <= 24 -> GlassLevel.RICH
            fps >= 44 && p95FrameMs <= 34 -> GlassLevel.BALANCED
            else -> GlassLevel.SMOOTH
        }
        // 取更保守的那个
        return if (byFps.ordinal < device.ceiling.ordinal) byFps else device.ceiling
    }
}
