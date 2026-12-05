package cn.traveljournal.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY date DESC, departTime DESC, updatedAt DESC")
    fun observeAll(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips ORDER BY date DESC, departTime DESC, updatedAt DESC")
    suspend fun getAll(): List<TripEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(trips: List<TripEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(trip: TripEntity)

    /** 撕票 / 取回：只动这两个字段，避免整行覆盖掉同步过来的新数据 */
    @Query("UPDATE trips SET tornAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun setTornAt(id: String, at: Long)

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM trips")
    suspend fun clear()
}

@Dao
interface TripPhotoDao {
    @Query("SELECT * FROM trip_photos ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<TripPhoto>>

    @Query("SELECT * FROM trip_photos WHERE tripId = :tripId ORDER BY createdAt ASC")
    suspend fun listFor(tripId: String): List<TripPhoto>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(photo: TripPhoto)

    @Query("DELETE FROM trip_photos WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM trip_photos WHERE tripId = :tripId")
    suspend fun deleteForTrip(tripId: String)

    @Query("SELECT * FROM trip_photos")
    suspend fun all(): List<TripPhoto>
}
