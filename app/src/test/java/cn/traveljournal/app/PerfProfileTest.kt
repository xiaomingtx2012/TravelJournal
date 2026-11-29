package cn.traveljournal.app

import cn.traveljournal.app.data.DeviceProbe
import cn.traveljournal.app.data.GlassLevel
import cn.traveljournal.app.data.PerfProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 画质档位推荐：低端机不能被实测的一时好运骗进"精致"，
 * 高端机也不该因为 debug 构建的额外开销被打成"流畅"。
 */
class PerfProfileTest {

    private val weak = DeviceProbe(cores = 4, maxFreqMhz = 1600, ramMb = 3072, sdk = 30, abi = "arm64-v8a")
    private val mid = DeviceProbe(cores = 8, maxFreqMhz = 2000, ramMb = 6144, sdk = 33, abi = "arm64-v8a")
    private val strong = DeviceProbe(cores = 8, maxFreqMhz = 3200, ramMb = 12288, sdk = 34, abi = "arm64-v8a")

    @Test
    fun smoothRunOnStrongDeviceIsRich() {
        assertEquals(GlassLevel.RICH, PerfProfile.recommend(fps = 60, p95FrameMs = 17, device = strong))
    }

    @Test
    fun mediumRunOnMidDeviceIsBalanced() {
        assertEquals(GlassLevel.BALANCED, PerfProfile.recommend(fps = 48, p95FrameMs = 24, device = mid))
    }

    @Test
    fun jankyRunFallsBackToSmooth() {
        assertEquals(GlassLevel.SMOOTH, PerfProfile.recommend(fps = 32, p95FrameMs = 45, device = strong))
    }

    @Test
    fun weakHardwareCapsEvenWithGoodNumbers() {
        // 4 核低频：哪怕这次测出 60fps，也只给流畅档
        assertEquals(GlassLevel.SMOOTH, PerfProfile.recommend(fps = 60, p95FrameMs = 16, device = weak))
    }

    @Test
    fun levelCodeRoundTrips() {
        GlassLevel.entries.forEach { assertEquals(it, GlassLevel.of(it.code)) }
        assertEquals(GlassLevel.BALANCED, GlassLevel.of("nonsense"))
        assertEquals(GlassLevel.BALANCED, GlassLevel.of(null))
    }

    @Test
    fun ceilingNeverExceedsDevice() {
        // 推荐值只能是"实测"与"设备上限"里更保守的一个
        listOf(weak, mid, strong).forEach { d ->
            val rich = PerfProfile.recommend(60, 16, d)
            assertTrue(rich.ordinal <= d.ceiling.ordinal)
        }
    }
}
