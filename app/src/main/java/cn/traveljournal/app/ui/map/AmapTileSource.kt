package cn.traveljournal.app.ui.map

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.pow

/**
 * 高德底图（GCJ-02 网格）。
 *
 * 高德瓦片只覆盖中国境内，境外会返回空白，所以按每块瓦片左上角的经纬度分流：
 * 境内走 wprd0x.is.autonavi.com（矢量标准图，含中文注记），境外回落到 OSM。
 *
 * 注意：瓦片源名称参与 osmdroid 的磁盘缓存目录，必须和 MAPNIK 区分开，
 * 否则会读到旧 OSM 缓存导致「换源不生效」。
 */
class AmapTileSource : OnlineTileSourceBase(
    "AmapGcj02", 3, 18, 256, ".png", arrayOf("https://wprd01.is.autonavi.com/")
) {

    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)

        val lat = tileLatitude(y, z)
        val lng = tileLongitude(x, z)

        return if (Gcj02.outsideChina(lat, lng)) {
            // 境外用 Esri 世界街道图（免费、无 key、全球覆盖，国内访问也比 OSM 稳）
            "https://server.arcgisonline.com/ArcGIS/rest/services" +
                "/World_Street_Map/MapServer/tile/$z/$y/$x"
        } else {
            val server = ((x + y) % 4 + 4) % 4 + 1
            "https://wprd0$server.is.autonavi.com/appmaptile" +
                "?x=$x&y=$y&z=$z&lang=zh_cn&size=1&scl=1&style=7"
        }
    }

    /** 瓦片左上角经度（Web Mercator）。 */
    private fun tileLongitude(x: Int, z: Int): Double =
        x / 2.0.pow(z) * 360.0 - 180.0

    /** 瓦片左上角纬度（Web Mercator）。 */
    private fun tileLatitude(y: Int, z: Int): Double {
        val n = PI - 2.0 * PI * y / 2.0.pow(z)
        return 180.0 / PI * atan(0.5 * (exp(n) - exp(-n)))
    }
}
