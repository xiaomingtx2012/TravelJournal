package cn.traveljournal.app

import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.isValidTime
import cn.traveljournal.app.ui.normalizeTimeInput
import cn.traveljournal.app.ui.padTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeUtilTest {

    @Test
    fun autoInsertsColon() {
        assertEquals("08:25", normalizeTimeInput("0825"))
        assertEquals("08", normalizeTimeInput("08"))
        assertEquals("08:2", normalizeTimeInput("082"))
        assertEquals("8:5", normalizeTimeInput("8:5"))
    }

    @Test
    fun validatesHoursAndMinutes() {
        assertTrue(isValidTime(""))
        assertTrue(isValidTime("00:00"))
        assertTrue(isValidTime("23:59"))
        assertTrue(isValidTime("8:5"))
        assertFalse(isValidTime("24:00"))
        assertFalse(isValidTime("12:60"))
        assertFalse(isValidTime("1225"))
    }

    @Test
    fun padsToTwoDigits() {
        assertEquals("08:05", padTime("8:5"))
        assertEquals("23:59", padTime("23:59"))
        assertEquals("", padTime(""))
        assertEquals("bad", padTime("bad"))
    }

    @Test
    fun timeRangeHandlesOvernight() {
        val t = TripEntity(
            id = "x", type = "flight", number = "CA981",
            fromName = "A", fromLat = 0.0, fromLng = 0.0,
            toName = "B", toLat = 1.0, toLng = 1.0, date = "2026-11-28",
            departTime = "23:45", arriveTime = "06:12", arriveDayOffset = 1
        )
        assertEquals("23:45 → 06:12+1", t.timeRange)
    }

    @Test
    fun timeRangeFallsBackToSingleSide() {
        val base = TripEntity(
            id = "y", type = "train", number = "G1",
            fromName = "A", fromLat = 0.0, fromLng = 0.0,
            toName = "B", toLat = 1.0, toLng = 1.0, date = "2026-11-28"
        )
        assertEquals("", base.timeRange)
        assertEquals("09:00", base.copy(departTime = "09:00").timeRange)
        assertEquals("12:00", base.copy(arriveTime = "12:00").timeRange)
    }
}
