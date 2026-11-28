package cn.traveljournal.app.ui

import android.content.Context
import android.graphics.*
import cn.traveljournal.app.data.distanceKm
import cn.traveljournal.app.data.local.TripEntity
import cn.traveljournal.app.ui.i18n.Strings
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

/** 分享卡片样式：四种配色与版式，画布统一 1080×1440，按比例缩放导出 */
enum class ShareStyle { OCEAN, MIDNIGHT, PAPER, SUNSET }

private data class Palette(
    val bgTop: Int,
    val bgBottom: Int,
    val fg: Int,
    val dim: Int,
    val flight: Int,
    val train: Int,
    val accent: Int,
    val hero: Boolean,
    val grid: Boolean,
    val panel: Boolean
)

/** 生成「我的足迹」分享卡片：Canvas 手绘，不依赖地图 SDK，四种样式 */
object ShareCard {

    private fun palette(style: ShareStyle): Palette = when (style) {
        ShareStyle.OCEAN -> Palette(
            bgTop = 0xFF0C3F8F.toInt(), bgBottom = 0xFF1769C4.toInt(),
            fg = Color.WHITE, dim = 0xB3FFFFFF.toInt(),
            flight = 0xFFFFD54F.toInt(), train = 0xFF8FD8CE.toInt(),
            accent = 0xFFFFD54F.toInt(), hero = false, grid = false, panel = false
        )
        ShareStyle.MIDNIGHT -> Palette(
            bgTop = 0xFF06080D.toInt(), bgBottom = 0xFF171D2A.toInt(),
            fg = 0xFFF6EFE1.toInt(), dim = 0x8CF6EFE1.toInt(),
            flight = 0xFFE9C97B.toInt(), train = 0xFF79B9A6.toInt(),
            accent = 0xFFE9C97B.toInt(), hero = true, grid = true, panel = false
        )
        ShareStyle.PAPER -> Palette(
            bgTop = 0xFFF8F3E9.toInt(), bgBottom = 0xFFEDE4D3.toInt(),
            fg = 0xFF1F1D1A.toInt(), dim = 0x991F1D1A.toInt(),
            flight = 0xFFB06A46.toInt(), train = 0xFF4E6B58.toInt(),
            accent = 0xFF1F1D1A.toInt(), hero = true, grid = false, panel = true
        )
        ShareStyle.SUNSET -> Palette(
            bgTop = 0xFFFF9463.toInt(), bgBottom = 0xFFAF2E63.toInt(),
            fg = Color.WHITE, dim = 0xCFFFFFFF.toInt(),
            flight = 0xFFFFF1CF.toInt(), train = 0xFFFFD9A8.toInt(),
            accent = 0xFFFFF1CF.toInt(), hero = true, grid = false, panel = false
        )
    }

    /** 样式色卡，给选择器画小方块用 */
    fun gradient(style: ShareStyle): IntArray = when (style) {
        ShareStyle.OCEAN -> intArrayOf(0xFF0C3F8F.toInt(), 0xFF1769C4.toInt())
        ShareStyle.MIDNIGHT -> intArrayOf(0xFF06080D.toInt(), 0xFF2A3346.toInt())
        ShareStyle.PAPER -> intArrayOf(0xFFF8F3E9.toInt(), 0xFFE3D7C0.toInt())
        ShareStyle.SUNSET -> intArrayOf(0xFFFF9463.toInt(), 0xFFAF2E63.toInt())
    }

    fun render(
        context: Context,
        trips: List<TripEntity>,
        strings: Strings,
        style: ShareStyle,
        scale: Float = 1f
    ): Bitmap {
        val w = (1080 * scale).roundToInt().coerceAtLeast(1)
        val h = (1440 * scale).roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        draw(canvas, trips, strings, style)
        return bmp
    }

    fun save(context: Context, bitmap: Bitmap): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "travel_card.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    /* ---------------- 绘制 ---------------- */

    private fun draw(c: Canvas, trips: List<TripEntity>, str: Strings, style: ShareStyle) {
        val p = palette(style)
        val w = 1080f
        val h = 1440f
        val pad = 64f

        // 背景
        c.drawPaint(Paint().apply {
            shader = LinearGradient(
                0f, 0f, w * 0.35f, h,
                p.bgTop, p.bgBottom, Shader.TileMode.CLAMP
            )
        })

        if (style == ShareStyle.SUNSET) {
            // 两团柔光，让渐变没那么平
            c.drawCircle(w * 0.86f, 190f, 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; alpha = 16
            })
            c.drawCircle(-40f, h * 0.62f, 300f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; alpha = 10
            })
        }
        if (p.grid) {
            val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.fg; alpha = 12; strokeWidth = 1f
            }
            var x = pad
            while (x < w - pad) { c.drawLine(x, 220f, x, h - 150f, grid); x += 64f }
            var y = 220f
            while (y < h - 150f) { c.drawLine(pad, y, w - pad, y, grid); y += 64f }
        }

        val flights = trips.count { it.type == "flight" }
        val trains = trips.count { it.type == "train" }
        val cities = (trips.map { it.fromName } + trips.map { it.toName }).toSet().size
        val km = trips.sumOf { distanceKm(it.fromLat, it.fromLng, it.toLat, it.toLng) }
        val kmText = "%.0f".format(km)
        val summary = if (p.hero) str.shareCounts(trips.size, flights, trains)
        else str.shareSummary(trips.size, flights, trains, kmText)

        // 标题
        val titlePaint = textPaint(p.fg, 58f, bold = true).apply {
            if (style == ShareStyle.PAPER) letterSpacing = 0.12f
        }
        c.drawText(str.shareTitle, pad, 136f, titlePaint)

        if (style == ShareStyle.PAPER) {
            c.drawLine(pad, 168f, w - pad, 168f, Paint().apply {
                color = p.fg; alpha = 40; strokeWidth = 2f
            })
        }

        var mapTop = 262f
        var mapBottom = 1118f

        if (p.hero) {
            // 大数字：把总里程做成海报主视觉
            val numPaint = textPaint(p.fg, 158f, bold = true)
            c.drawText(kmText, pad, 372f, numPaint)
            val numW = numPaint.measureText(kmText)
            c.drawText("km", pad + numW + 16f, 372f, textPaint(p.dim, 34f, bold = true))
            c.drawText(summary, pad, 424f, textPaint(p.dim, 27f))
            mapTop = 476f
            mapBottom = 1112f
        } else {
            c.drawText(summary, pad, 186f, textPaint(p.dim, 27f))
        }

        drawMap(c, trips, p, str, pad, mapTop, w - pad * 2, mapBottom - mapTop)

        // 底部：图例 + 明细 / 统计
        val bottomTop = mapBottom + 44f
        if (p.hero) {
            val cols = listOf(
                str.flights to "$flights",
                str.trains to "$trains",
                str.citiesLabel to "$cities"
            )
            val colW = (w - pad * 2) / cols.size
            cols.forEachIndexed { i, (label, value) ->
                val x = pad + colW * i
                c.drawText(value, x, bottomTop + 48f, textPaint(p.fg, 46f, bold = true))
                c.drawText(label, x, bottomTop + 82f, textPaint(p.dim, 22f))
            }
            if (p.panel) {
                c.drawLine(pad, bottomTop - 22f, w - pad, bottomTop - 22f, Paint().apply {
                    color = p.fg; alpha = 32; strokeWidth = 1.5f
                })
            }
        } else {
            var y = bottomTop + 10f
            trips.take(3).forEach { t ->
                val icon = if (t.type == "flight") "✈" else "🚄"
                val line = "$icon  ${t.date}  ${t.fromName} → ${t.toName}"
                val paint = textPaint(p.fg, 27f).apply { alpha = 225 }
                c.drawText(ellipsize(line, w - pad * 2, paint), pad, y, paint)
                y += 44f
            }
        }

        c.drawText(str.shareFooter, pad, h - 42f, textPaint(p.dim, 23f))
    }

    private fun drawMap(
        c: Canvas, trips: List<TripEntity>, p: Palette, str: Strings,
        left: Float, top: Float, width: Float, height: Float
    ) {
        if (p.panel) {
            val rect = RectF(left - 26f, top - 26f, left + width + 26f, top + height + 26f)
            c.drawRoundRect(rect, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2f; color = p.fg; alpha = 44
            })
        }
        if (trips.isEmpty()) {
            val paint = textPaint(p.dim, 28f)
            c.drawText(str.mapEmpty.lines().first(), left + 12f, top + height / 2, paint)
            return
        }

        val lats = trips.flatMap { listOf(it.fromLat, it.toLat) }
        val lngs = trips.flatMap { listOf(it.fromLng, it.toLng) }
        val minLat = lats.min() - 2.4; val maxLat = lats.max() + 2.4
        val minLng = lngs.min() - 3.4; val maxLng = lngs.max() + 3.4
        val spanLat = (maxLat - minLat).takeIf { it > 0.01 } ?: 1.0
        val spanLng = (maxLng - minLng).takeIf { it > 0.01 } ?: 1.0

        fun px(lat: Double, lng: Double) = PointF(
            left + ((lng - minLng) / spanLng).toFloat() * width,
            top + (1f - ((lat - minLat) / spanLat).toFloat()) * height
        )

        trips.forEach { t ->
            val p1 = px(t.fromLat, t.fromLng)
            val p2 = px(t.toLat, t.toLng)
            val isFlight = t.type == "flight"
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isFlight) p.flight else p.train
                strokeWidth = if (isFlight) 4.5f else 6f
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                if (isFlight) pathEffect = DashPathEffect(floatArrayOf(18f, 13f), 0f)
            }
            val midX = (p1.x + p2.x) / 2; val midY = (p1.y + p2.y) / 2
            val dx = p2.x - p1.x; val dy = p2.y - p1.y
            val ctrl = PointF(midX - dy * 0.16f, midY + dx * 0.16f)
            val path = Path().apply { moveTo(p1.x, p1.y); quadTo(ctrl.x, ctrl.y, p2.x, p2.y) }
            c.drawPath(path, line)
        }

        // 端点：外圈淡色 + 内点实心，并标注地名，让海报能看出飞去了哪
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.fg }
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.fg; alpha = 46 }
        val labelPaint = textPaint(p.dim, 21f)
        val placed = mutableListOf<RectF>()
        trips.flatMap { listOf(px(it.fromLat, it.fromLng) to it.fromName, px(it.toLat, it.toLng) to it.toName) }
            .distinctBy { "${it.first.x.roundToInt()},${it.first.y.roundToInt()}" }
            .forEach { (pt, name) ->
                c.drawCircle(pt.x, pt.y, 15f, halo)
                c.drawCircle(pt.x, pt.y, 6.5f, dot)
                val short = shortName(name)
                if (short.isBlank()) return@forEach
                val w = labelPaint.measureText(short)
                val rightSide = pt.x + w + 26f < left + width
                val x = if (rightSide) pt.x + 14f else pt.x - 14f - w
                val baseline = pt.y + 7f
                val box = RectF(x - 5f, baseline - 20f, x + w + 5f, baseline + 7f)
                // 同城几个机场/车站坐标几乎重合，标签互相压住就跳过，只留第一个
                if (placed.any { RectF.intersects(it, box) }) return@forEach
                placed.add(box)
                // 先描一圈底色再写字，标签压在航线上也能看清
                val haloText = Paint(labelPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 6f
                    color = p.bgBottom
                    strokeJoin = Paint.Join.ROUND
                }
                c.drawText(short, x, baseline, haloText)
                c.drawText(short, x, baseline, labelPaint)
            }
    }

    /** 机场/车站名去掉后缀，海报上不至于太长 */
    private fun shortName(name: String): String =
        name.replace(Regex("(国际机场|机场|火车站|站)$"), "").take(9)

    private fun textPaint(color: Int, size: Float, bold: Boolean = false) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            isSubpixelText = true
        }

    private fun ellipsize(text: String, maxWidth: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidth) return text
        var cut = text
        while (cut.isNotEmpty() && paint.measureText("$cut…") > maxWidth) cut = cut.dropLast(1)
        return "$cut…"
    }
}
