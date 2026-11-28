package cn.traveljournal.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 行程照片：机场、火车站、登机牌等。
 * 只保存在本机应用私有目录，不进云同步、不进 WebDAV 备份，也不含有任何上传逻辑。
 */
@Entity(tableName = "trip_photos", indices = [Index("tripId")])
data class TripPhoto(
    @PrimaryKey val id: String,
    val tripId: String,
    val path: String,
    val createdAt: Long = System.currentTimeMillis()
)
