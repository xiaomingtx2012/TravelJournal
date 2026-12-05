package cn.traveljournal.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey val id: String,          // UUID
    val type: String,                    // "flight" | "train"
    val number: String,                  // 航班号 / 车次
    val fromName: String,
    val fromLat: Double,
    val fromLng: Double,
    val toName: String,
    val toLat: Double,
    val toLng: Double,
    val date: String,                    // yyyy-MM-dd
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val departTime: String = "",         // HH:mm，实际出发 / 发车时间
    val arriveTime: String = "",         // HH:mm，实际到达时间
    val arriveDayOffset: Int = 0,        // 到达跨天数，红眼航班常见 +1
    val fromTerminal: String = "",       // 出发航站楼 / 车站站台
    val toTerminal: String = "",         // 到达航站楼
    /** 撕票时间戳：大于 0 表示副票已撕下、正票收进了集票箱；0 表示还在待检票 */
    val tornAt: Long = 0
) {
    /** 列表里显示的时刻，如 08:25 → 11:00+1 */
    val timeRange: String
        get() = when {
            departTime.isBlank() && arriveTime.isBlank() -> ""
            arriveTime.isBlank() -> departTime
            departTime.isBlank() -> arriveTime
            else -> "$departTime → $arriveTime" + if (arriveDayOffset > 0) "+$arriveDayOffset" else ""
        }
}
