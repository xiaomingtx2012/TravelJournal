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
    val updatedAt: Long = System.currentTimeMillis()
)
