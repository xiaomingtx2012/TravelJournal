package cn.traveljournal.app

import cn.traveljournal.app.data.barcodeBits
import cn.traveljournal.app.data.canTear
import cn.traveljournal.app.data.isTorn
import cn.traveljournal.app.data.isUpcoming
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.data.shouldTear
import cn.traveljournal.app.data.stationCode
import cn.traveljournal.app.data.tearProgress
import cn.traveljournal.app.data.ticketNo
import cn.traveljournal.app.data.ticketTilt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** 检票 / 撕票的纯逻辑：时间判定、票号条码的稳定性、撕票阈值 */
class TicketLogicTest {

    private fun trip(
        id: String = "t1",
        date: String = "2030-01-01",
        time: String = "08:00",
        tornAt: Long = 0
    ) = TripEntity(
        id = id, type = "flight", number = "MU5103",
        fromName = "上海虹桥国际机场", fromLat = 31.19, fromLng = 121.33,
        toName = "北京首都国际机场", toLat = 40.08, toLng = 116.58,
        date = date, departTime = time, tornAt = tornAt
    )

    /** 相对今天第 n 天的日期，避免测试跟着日历老化 */
    private fun dateAt(days: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, days) }
        return "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /** 今天某个时刻的时间戳，当「现在」用 */
    private fun todayAt(hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun futureTripIsUpcoming() {
        assertTrue(isUpcoming(dateAt(3), "08:00"))
    }

    @Test
    fun pastTripIsNotUpcoming() {
        assertFalse(isUpcoming(dateAt(-3), "08:00"))
    }

    @Test
    fun todayCountsUntilDepartureTime() {
        val noon = todayAt(12, 0)
        assertTrue(isUpcoming(dateAt(0), "18:30", noon))
        assertFalse(isUpcoming(dateAt(0), "07:00", noon))
    }

    /** 只填日期不填时刻：按当天 23:59 算，别让今天要坐的航班一过零点就变"已出行" */
    @Test
    fun blankTimeMeansEndOfDay() {
        val noon = todayAt(12, 0)
        assertTrue(isUpcoming(dateAt(0), "", noon))
        assertTrue(isUpcoming(dateAt(0), "  ", noon))
    }

    @Test
    fun brokenDateIsNeverUpcoming() {
        assertFalse(isUpcoming("2030/01/01", "08:00", 0L))
        assertFalse(isUpcoming("", "08:00", 0L))
        assertFalse(isUpcoming("2030-13-40", "08:00", 0L))
    }

    @Test
    fun tornTripCannotBeTornAgain() {
        val date = dateAt(3)
        assertTrue(trip(date = date).canTear())
        assertFalse(trip(date = date, tornAt = 1234L).canTear())
        assertTrue(trip(date = date, tornAt = 1234L).isTorn)
    }

    @Test
    fun departedTripCannotBeTorn() {
        assertFalse(trip(date = dateAt(-1)).canTear())
    }

    @Test
    fun ticketNumberIsStableAndSixDigits() {
        val a = ticketNo("abc-123")
        assertEquals(a, ticketNo("abc-123"))
        assertEquals(6, a.length)
        assertTrue(a.all { it.isDigit() })
    }

    @Test
    fun barcodeIsDeterministicAndBounded() {
        val bits = barcodeBits("abc-123", 40)
        assertEquals(40, bits.size)
        assertEquals(bits, barcodeBits("abc-123", 40))
        // 至少得有两根黑条，不然画出来是一张白纸
        assertTrue(bits.count { it } > 4)
        assertTrue(bits.count { !it } > 4)
    }

    @Test
    fun stationCodeUsesTwoHanOrThreeLatinLetters() {
        assertEquals("上海", stationCode("上海虹桥国际机场"))
        assertEquals("北京", stationCode("北京南站"))
        assertEquals("SHA", stationCode("Shanghai Hongqiao"))
        assertEquals("—", stationCode(""))
        assertEquals("首·", stationCode("首"))
    }

    @Test
    fun tearProgressIsClamped() {
        assertEquals(0f, tearProgress(-40f, 100f), 0.001f)
        assertEquals(0.5f, tearProgress(50f, 100f), 0.001f)
        assertEquals(1f, tearProgress(400f, 100f), 0.001f)
        assertEquals(0f, tearProgress(50f, 0f), 0.001f)
    }

    @Test
    fun dragPastHalfTearsEvenWithoutSpeed() {
        assertTrue(shouldTear(60f, 100f, 0f))
        assertFalse(shouldTear(40f, 100f, 0f))
    }

    @Test
    fun quickFlickTearsEarly() {
        assertTrue(shouldTear(25f, 100f, 1200f))
        // 甩得再快，几乎没拉开也不撕：避免点一下就飞出去
        assertFalse(shouldTear(5f, 100f, 3000f))
    }

    @Test
    fun tiltStaysSubtleAndStable() {
        val ids = listOf("a", "b", "c", "d", "e", "f", "g", "h")
        ids.forEach { id ->
            val t = ticketTilt(id)
            assertEquals(t, ticketTilt(id), 0.0001f)
            assertTrue(t in -2.4f..2.4f)
        }
    }
}
