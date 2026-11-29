package cn.traveljournal.app

import cn.traveljournal.app.ui.map.Gcj02
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 高德底图用的是 GCJ-02 网格，点位必须先纠偏。
 * 这里用公开的参考点校验转换结果，避免「地图换源后标记整体偏移几百米」。
 */
class Gcj02Test {

    @Test
    fun beijingTiananmenMatchesReference() {
        val p = Gcj02.fromWgs84(39.90869, 116.39123)
        assertEquals(39.910091, p[0], 5e-5)
        assertEquals(116.397471, p[1], 5e-5)
    }

    @Test
    fun shanghaiHongqiaoMatchesReference() {
        val p = Gcj02.fromWgs84(31.1979, 121.3363)
        assertEquals(31.195973, p[0], 5e-5)
        assertEquals(121.340859, p[1], 5e-5)
    }

    @Test
    fun offsetIsHundredsOfMetersInsideChina() {
        val lat = 39.90869
        val lng = 116.39123
        val p = Gcj02.fromWgs84(lat, lng)
        val dy = abs(p[0] - lat) * 111_320.0
        val dx = abs(p[1] - lng) * 111_320.0 * 0.766 // cos(39.9°)
        val meters = kotlin.math.hypot(dx, dy)
        assertTrue("offset should be ~500m, was $meters", meters in 300.0..800.0)
    }

    @Test
    fun overseasCoordinatesAreUntouched() {
        val p = Gcj02.fromWgs84(35.6812, 139.7671) // 东京站
        assertEquals(35.6812, p[0], 1e-9)
        assertEquals(139.7671, p[1], 1e-9)
        assertTrue(Gcj02.outsideChina(35.6812, 139.7671))
        assertFalse(Gcj02.outsideChina(31.1979, 121.3363))
    }
}
