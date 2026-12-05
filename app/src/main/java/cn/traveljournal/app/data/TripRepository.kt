package cn.traveljournal.app.data

import android.content.Context
import android.net.Uri
import cn.traveljournal.app.data.local.AppDatabase
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.data.local.TripPhoto
import cn.traveljournal.app.data.remote.ApiClient
import cn.traveljournal.app.data.remote.Place
import cn.traveljournal.app.data.remote.PushBody
import cn.traveljournal.app.ui.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.*

class TripRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = AppDatabase.get(appContext)
    private val dao = db.tripDao()
    private val photoDao = db.photoDao()
    private val prefs = appContext.getSharedPreferences("travel_prefs", Context.MODE_PRIVATE)

    val trips: Flow<List<TripEntity>> = dao.observeAll()

    /** 全部行程照片（仅本机，用于列表缩略图） */
    val photos: Flow<List<TripPhoto>> = photoDao.observeAll()

    /** 设备 ID：云同步的身份标识，自动生成无需注册 */
    val deviceId: String
        get() = prefs.getString("device_id", null) ?: UUID.randomUUID().toString()
            .also { prefs.edit().putString("device_id", it).apply() }

    suspend fun save(trip: TripEntity) = dao.upsert(trip.copy(updatedAt = System.currentTimeMillis()))

    /** 撕下副票：正票进集票箱。时间戳同时写进 updatedAt，云同步才知道这条改过 */
    suspend fun tearTicket(id: String) = dao.setTornAt(id, System.currentTimeMillis())

    /** 从集票箱里取回，重新变成待检票状态 */
    suspend fun untieTicket(id: String) = dao.setTornAt(id, 0)

    suspend fun delete(id: String) {
        dao.deleteById(id)
        deletePhotosOf(id)
    }

    suspend fun searchPlaces(q: String, type: String): List<Place> =
        ApiClient.api.searchPlaces(q, type.ifBlank { null }).results

    /** 查询车次全部经停站（供用户选择上车站/下车站） */
    suspend fun trainStops(number: String, date: String) = ApiClient.api.trainStops(
        number, date.ifBlank { java.time.LocalDate.now().toString() })

    suspend fun lookup(number: String, date: String, type: String) =
        if (type == "flight") ApiClient.api.flightSearch(
            number, date.ifBlank { java.time.LocalDate.now().toString() })
        else ApiClient.api.trainSearch(
            number, date.ifBlank { java.time.LocalDate.now().toString() })

    /* ---------- 照片：只在本机，永不上传 ---------- */

    suspend fun photosFor(tripId: String): List<TripPhoto> = photoDao.listFor(tripId)

    suspend fun addPhoto(tripId: String, uri: Uri): Result<Unit> = runCatching {
        val path = withContext(Dispatchers.IO) { PhotoStore.import(appContext, uri) }
            ?: error(tr("读取图片失败，换一张试试", "Couldn't read that image, try another one"))
        photoDao.insert(TripPhoto(UUID.randomUUID().toString(), tripId, path))
    }

    suspend fun deletePhoto(photo: TripPhoto) {
        photoDao.deleteById(photo.id)
        PhotoStore.delete(photo.path)
    }

    suspend fun deletePhotosOf(tripId: String) {
        photoDao.listFor(tripId).forEach { PhotoStore.delete(it.path) }
        photoDao.deleteForTrip(tripId)
    }

    /** 指向已不存在行程的照片（取消新建、云同步删掉记录等），一并清掉 */
    suspend fun pruneOrphanPhotos() {
        val alive = dao.getAll().map { it.id }.toSet()
        photoDao.all().filter { it.tripId !in alive }.forEach {
            photoDao.deleteById(it.id)
            PhotoStore.delete(it.path)
        }
    }

    /** 读取全部行程（备份用，不含照片） */
    suspend fun allTrips(): List<TripEntity> = dao.getAll()

    /** 把外部行程合并进本地：同 id 取 updatedAt 较新者，不删除本机独有记录 */
    suspend fun mergeIncoming(remote: List<TripEntity>): Int {
        val merged = (dao.getAll() + remote)
            .groupBy { it.id }
            .map { (_, list) -> list.maxBy { it.updatedAt } }
        dao.clear()
        dao.upsertAll(merged)
        pruneOrphanPhotos()
        return merged.size
    }

    /** 双向合并同步：以 updatedAt 较新者为准 */
    suspend fun sync(): Result<Int> = runCatching {
        val local = dao.getAll()
        // 服务端可能存有旧版本写入、缺字段的记录，补齐后再合并
        val remote = TripJson.sanitize(ApiClient.api.pull(deviceId).trips ?: emptyList())
        val merged = (local + remote)
            .groupBy { it.id }
            .map { (_, list) -> list.maxBy { it.updatedAt } }
        dao.clear()
        dao.upsertAll(merged)
        ApiClient.api.push(deviceId, PushBody(merged))
        pruneOrphanPhotos()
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
