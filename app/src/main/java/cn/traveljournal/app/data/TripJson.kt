package cn.traveljournal.app.data

import cn.traveljournal.app.data.local.TripEntity
import com.google.gson.Gson
import com.google.gson.JsonObject

/**
 * 兼容旧数据：2.1.2 之前的备份、云同步记录没有起降时刻等字段，
 * Gson 反序列化会把这些 String 字段留成 null（Kotlin 默认值不会生效），
 * 用一次 JSON 往返把缺失字段补成空串 / 0，避免界面里 NPE。
 */
internal object TripJson {

    private val gson = Gson()

    private val stringFields = listOf(
        "id", "type", "number", "fromName", "toName", "date", "note",
        "departTime", "arriveTime", "fromTerminal", "toTerminal"
    )

    private fun patch(o: JsonObject) {
        stringFields.forEach { key ->
            if (!o.has(key) || o.get(key).isJsonNull) o.addProperty(key, "")
        }
        if (!o.has("arriveDayOffset") || o.get("arriveDayOffset").isJsonNull) {
            o.addProperty("arriveDayOffset", 0)
        }
        listOf("fromLat", "fromLng", "toLat", "toLng").forEach { key ->
            if (!o.has(key) || o.get(key).isJsonNull) o.addProperty(key, 0.0)
        }
        if (!o.has("updatedAt") || o.get("updatedAt").isJsonNull) {
            o.addProperty("updatedAt", 0L)
        }
        // 2.2.1 之前没有撕票字段，旧备份恢复后应该是「还没撕」
        if (!o.has("tornAt") || o.get("tornAt").isJsonNull) {
            o.addProperty("tornAt", 0L)
        }
    }

    fun sanitize(trips: List<TripEntity>): List<TripEntity> = trips.mapNotNull { t ->
        runCatching {
            val o = gson.toJsonTree(t).asJsonObject
            patch(o)
            val fixed = gson.fromJson(o, TripEntity::class.java)
            if (fixed.id.isBlank()) null else fixed
        }.getOrNull()
    }
}
