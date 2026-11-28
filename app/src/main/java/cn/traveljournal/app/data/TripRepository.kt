package cn.traveljournal.app.data

import android.content.Context
import cn.traveljournal.app.data.local.AppDatabase
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.data.remote.ApiClient
import cn.traveljournal.app.data.remote.Place
import cn.traveljournal.app.data.remote.PushBody
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.*

class TripRepository(context: Context) {
    private val dao = AppDatabase.get(context).tripDao()
    private val prefs = context.getSharedPreferences("travel_prefs", Context.MODE_PRIVATE)

    val trips: Flow<List<TripEntity>> = dao.observeAll()

    /** 设备 ID：云同步的身份标识，自动生成无需注册 */
    val deviceId: String
        get() = prefs.getString("device_id", null) ?: UUID.randomUUID().toString()
            .also { prefs.edit().putString("device_id", it).apply() }

    suspend fun save(trip: TripEntity) = dao.upsert(trip.copy(updatedAt = System.currentTimeMillis()))
    suspend fun delete(id: String) = dao.deleteById(id)

    suspend fun searchPlaces(q: String, type: String): List<Place> =
        ApiClient.api.searchPlaces(q, type.ifBlank { null }).results

    /** 查询车次全部经停站（供用户选择上车站/下车站） */
    suspend fun trainStops(number: String, date: String) = ApiClient.api.trainStops(
        number, date.ifBlank { java.time.LocalDate.now().toString() })

    suspend fun lookup(number: String, date: String, type: String) =
        if (type == "flight") ApiClient.api.flightSearch(number)
        else ApiClient.api.trainSearch(
            number, date.ifBlank { java.time.LocalDate.now().toString() })

    /** 读取全部行程（备份用） */
    suspend fun allTrips(): List<TripEntity> = dao.getAll()

    /** 把外部行程合并进本地：同 id 取 updatedAt 较新者，不删除本机独有记录 */
    suspend fun mergeIncoming(remote: List<TripEntity>): Int {
        val merged = (dao.getAll() + remote)
            .groupBy { it.id }
            .map { (_, list) -> list.maxBy { it.updatedAt } }
        dao.clear()
        dao.upsertAll(merged)
        return merged.size
    }

    /** 双向合并同步：以 updatedAt 较新者为准 */
    suspend fun sync(): Result<Int> = runCatching {
        val local = dao.getAll()
        val remote = ApiClient.api.pull(deviceId).trips ?: emptyList()
        val merged = (local + remote)
            .groupBy { it.id }
            .map { (_, list) -> list.maxBy { it.updatedAt } }
        dao.clear()
        dao.upsertAll(merged)
        ApiClient.api.push(deviceId, PushBody(merged))
        merged.size
    }
}

/** Haversine 距离（公里） */
fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    return 2 * r * asin(sqrt(a))
}
