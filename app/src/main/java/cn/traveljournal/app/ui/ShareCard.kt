package cn.traveljournal.app.ui

import android.content.Context
import android.graphics.*
import cn.traveljournal.app.data.distanceKm
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.i18n.Strings
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

/** 生成「我的足迹」分享卡片 PNG（Canvas 手绘中国轮廓内的轨迹，不依赖地图 SDK） */
object ShareCard {

    fun create(context: Context, trips: List<TripEntity>, str: Strings): File {
        val w = 1080; val h = 1440
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // 背景渐变
        c.drawPaint(Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(),
                0xFF0D47A1.toInt(), 0xFF1565C0.toInt(), Shader.TileMode.CLAMP)
        })

        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val title = Paint(white).apply { textSize = 64f; typeface = Typeface.DEFAULT_BOLD }
        val sub = Paint(white).apply { textSize = 34f; alpha = 200 }

        c.drawText(str.shareTitle, 60f, 130f, title)
        val flights = trips.count { it.type == "flight" }
        val trains = trips.count { it.type == "train" }
        val km = trips.sumOf { distanceKm(it.fromLat, it.fromLng, it.toLat, it.toLng) }
        c.drawText(str.shareSummary(trips.size, flights, trains, "%.0f".format(km)),
            60f, 195f, sub)

        if (trips.isNotEmpty()) {
            // 经纬度 -> 画布坐标（自动取景）
            val lats = trips.flatMap { listOf(it.fromLat, it.toLat) }
            val lngs = trips.flatMap { listOf(it.fromLng, it.toLng) }
            val minLat = lats.min() - 2; val maxLat = lats.max() + 2
            val minLng = lngs.min() - 3; val maxLng = lngs.max() + 3
            val mapTop = 260f; val mapH = 900f; val mapW = w - 120f
            fun px(lat: Double, lng: Double): PointF {
                val x = 60f + ((lng - minLng) / (maxLng - minLng)).toFloat() * mapW
                val y = mapTop + (1f - ((lat - minLat) / (maxLat - minLat)).toFloat()) * mapH
                return PointF(x, y)
            }

            // 轨迹线
            trips.forEach { t ->
                val p1 = px(t.fromLat, t.fromLng); val p2 = px(t.toLat, t.toLng)
                val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (t.type == "flight") 0xFFFFD54F.toInt() else 0xFF80CBC4.toInt()
                    strokeWidth = 5f; style = Paint.Style.STROKE
                    if (t.type == "flight") pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
                }
                // 微弯弧线
                val midX = (p1.x + p2.x) / 2; val midY = (p1.y + p2.y) / 2
                val dx = p2.x - p1.x; val dy = p2.y - p1.y
                val ctrl = PointF(midX - dy * 0.15f, midY + dx * 0.15f)
                val path = Path().apply { moveTo(p1.x, p1.y); quadTo(ctrl.x, ctrl.y, p2.x, p2.y) }
                c.drawPath(path, line)
            }
            // 端点
            trips.flatMap { listOf(px(it.fromLat, it.fromLng) to it.fromName,
                                   px(it.toLat, it.toLng) to it.toName) }
                .forEach { (p, _) ->
                    c.drawCircle(p.x, p.y, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                }
        }

        // 底部行程摘要（最近 5 条）
        var y = 1260f
        val item = Paint(white).apply { textSize = 30f; alpha = 220 }
        trips.take(5).forEach { t ->
            val icon = if (t.type == "flight") "✈" else "🚄"
            c.drawText("$icon ${t.date}  ${t.fromName} → ${t.toName}", 60f, y, item)
            y += 48f
        }
        val brand = Paint(white).apply { textSize = 26f; alpha = 150 }
        c.drawText(str.shareFooter, 60f, h - 40f, brand)

        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "travel_card.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }
}
