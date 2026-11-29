package cn.traveljournal.app

import cn.traveljournal.app.data.remote.GitHubRelease
import cn.traveljournal.app.data.remote.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 更新通道选择：正式版用户不该被自动推 beta，但手动检查要能看到 beta。
 * 这条逻辑之前用 /releases/latest 实现，会永久跳过 beta，属于容易复发的坑。
 */
class UpdateChannelTest {

    private fun rel(tag: String, pre: Boolean) = GitHubRelease(
        tagName = tag,
        name = tag,
        body = "",
        htmlUrl = "https://example.com/$tag",
        publishedAt = null,
        prerelease = pre,
        assets = null
    )

    private val list = listOf(
        rel("v2.1.3-beta", true),
        rel("v2.1.2", false),
        rel("v2.1.1", false)
    )

    @Test
    fun stableChannelSkipsPrerelease() {
        val picked = UpdateChecker.pickRelease(list, allowPrerelease = false)
        assertEquals("v2.1.2", picked?.tagName)
    }

    @Test
    fun manualCheckSeesBeta() {
        val picked = UpdateChecker.pickRelease(list, allowPrerelease = true)
        assertEquals("v2.1.3-beta", picked?.tagName)
    }

    @Test
    fun onlyBetaAndStableChannelYieldsNothing() {
        assertNull(UpdateChecker.pickRelease(listOf(rel("v2.1.3-beta", true)), false))
    }

    @Test
    fun betaIsNewerThanStable() {
        assertTrue(UpdateChecker.compareVersion("2.1.3-beta", "2.1.2") > 0)
        assertTrue(UpdateChecker.compareVersion("2.1.3", "2.1.3-beta") > 0)
        assertEquals(0, UpdateChecker.compareVersion("2.1.2", "2.1.2"))
    }

    @Test
    fun prereleaseSequenceIsOrdered() {
        // beta2 必须比 beta 新，否则同版本的第二轮测试包推不出去
        assertTrue(UpdateChecker.compareVersion("2.1.3-beta2", "2.1.3-beta") > 0)
        assertTrue(UpdateChecker.compareVersion("2.1.3-beta10", "2.1.3-beta9") > 0)
        assertTrue(UpdateChecker.compareVersion("2.1.3", "2.1.3-beta2") > 0)
        assertTrue(UpdateChecker.compareVersion("2.1.3-rc1", "2.1.3-beta2") > 0)
        assertEquals(0, UpdateChecker.compareVersion("2.1.3-beta1", "2.1.3-beta"))
    }

    @Test
    fun prereleaseSubVersionIsOrdered() {
        // beta2.1 > beta2：只改小版本号的测试包也要能推给装了 beta2 的人
        assertTrue(UpdateChecker.compareVersion("2.1.3-beta2.1", "2.1.3-beta2") > 0)
        assertTrue(UpdateChecker.compareVersion("2.1.3-beta2.2", "2.1.3-beta2.1") > 0)
        assertTrue(UpdateChecker.compareVersion("2.1.3-beta3", "2.1.3-beta2.9") > 0)
        assertTrue(UpdateChecker.compareVersion("2.1.3", "2.1.3-beta2.1") > 0)
        assertEquals(0, UpdateChecker.compareVersion("2.1.3-beta2", "2.1.3-beta2.0"))
    }
}
