package cn.traveljournal.app

import cn.traveljournal.app.data.BackupFile
import cn.traveljournal.app.data.TripJson
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 旧版本备份 / 云同步数据缺少新字段时不能崩，也不能把 null 带进界面 */
class DataCompatTest {

    private val gson = Gson()

    @Test
    fun oldBackupGetsDefaultTimes() {
        val old = """
            {"version":1,"app":"TravelJournal","deviceId":"d","exportedAt":1,
             "trips":[{"id":"a","type":"train","number":"G1","fromName":"北京南站",
                       "fromLat":39.8,"fromLng":116.3,"toName":"南京南站","toLat":31.9,
                       "toLng":118.7,"date":"2026-01-01","updatedAt":1700000000000}]}
        """.trimIndent()
        val parsed = gson.fromJson(old, BackupFile::class.java)
        val clean = TripJson.sanitize(parsed.trips.orEmpty())

        assertEquals(1, clean.size)
        assertEquals("", clean[0].departTime)
        assertEquals("", clean[0].arriveTime)
        assertEquals("", clean[0].fromTerminal)
        assertEquals(0, clean[0].arriveDayOffset)
        assertEquals("", clean[0].note)
        assertEquals("G1", clean[0].number)
        // 2.2.1 之前没有撕票字段，恢复后应该还是「待检票」
        assertEquals(0L, clean[0].tornAt)
    }

    @Test
    fun brokenTripIsDroppedInsteadOfCrashing() {
        val parsed = gson.fromJson("""{"trips":[{"type":"train"}]}""", BackupFile::class.java)
        val clean = TripJson.sanitize(parsed.trips.orEmpty())
        assertTrue(clean.isEmpty())
    }
}
