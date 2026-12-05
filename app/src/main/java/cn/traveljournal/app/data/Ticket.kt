package cn.traveljournal.app.data

import cn.traveljournal.app.data.local.TripEntity
import java.util.Calendar
import java.util.Locale
import java.util.Random

/**
 * 票根逻辑。全部是纯函数（不碰 Compose、不碰 Context），方便直接跑单元测试。
 *
 * 票面上的「票号」「条码」「站名缩写」都由行程 id 稳定派生：
 * 同一条行程每次打开长得一模一样，撕票之后收进票箱也不会变样。
 */

/** 是否已经撕过票（正票在集票箱里） */
val TripEntity.isTorn: Boolean get() = tornAt > 0

private val DATE_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
private val TIME_RE = Regex("^(\\d{1,2}):(\\d{2})$")

/**
 * 这段行程是否还没出发。
 *
 * 只填了日期没填时刻的行程按当天 23:59 算：否则「今天 00:00 一过」就把今天要坐的
 * 航班判成已出行，明明还没登机却撕不了票。日期本身填错/为空时一律当作已出行，
 * 宁可不给撕，也不要在一条读不出时间的记录上瞎撕。
 */
fun isUpcoming(date: String, departTime: String, now: Long = System.currentTimeMillis()): Boolean {
    if (!DATE_RE.matches(date)) return false
    val parts = date.split("-").mapNotNull { it.toIntOrNull() }
    if (parts.size != 3) return false
    val hm = TIME_RE.find(departTime.trim())
    val hour = hm?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 0..23 } ?: 23
    val minute = hm?.groupValues?.get(2)?.toIntOrNull()?.takeIf { it in 0..59 } ?: 59
    val cal = Calendar.getInstance().apply {
        clear()
        set(parts[0], parts[1] - 1, parts[2], hour, minute, 0)
    }
    // Calendar 是宽容的：2030-13-40 会被滚到 2031 年，得回读一遍确认日期没被改写
    if (cal.get(Calendar.YEAR) != parts[0] ||
        cal.get(Calendar.MONTH) != parts[1] - 1 ||
        cal.get(Calendar.DAY_OF_MONTH) != parts[2]
    ) return false
    return cal.timeInMillis > now
}

/** 可以检票：还没出发，而且还没撕过 */
fun TripEntity.canTear(now: Long = System.currentTimeMillis()): Boolean =
    !isTorn && isUpcoming(date, departTime, now)

/** 票号：id 的 32 位哈希取后 6 位，同一条行程永远是同一个号 */
fun ticketNo(id: String): String =
    String.format(Locale.US, "%06d", (id.hashCode().toLong() and 0xFFFFFFFFL) % 1_000_000L)

/** 票面条码：由 id 派生的黑白条序列，画出来像真的，读不出任何信息 */
fun barcodeBits(id: String, bars: Int = 56): List<Boolean> {
    val seed = id.hashCode().toLong() * 1_000_003L + 17
    val rnd = Random(seed)
    return List(bars) { rnd.nextFloat() < 0.55f }
}

/**
 * 站名缩写：英文取前三个字母（Shanghai → SHA），中文取前两个字（上海虹桥国际机场 → 上海）。
 * 取不到就给一个占位符，不要凭空造一个看起来像 IATA 代码的东西。
 */
fun stationCode(name: String): String {
    val text = name.trim()
    if (text.isEmpty()) return "—"
    val latin = text.filter { it in 'A'..'Z' || it in 'a'..'z' }
    if (latin.length >= 3) return latin.take(3).uppercase(Locale.US)
    val han = text.filter { it.code in 0x4E00..0x9FFF }
    return when {
        han.length >= 2 -> han.take(2)
        han.length == 1 -> "$han·"
        else -> text.take(3).uppercase(Locale.US)
    }
}

/** 撕到一半时的进度：横向拖了多远 / 副票宽度，夹在 0..1 */
fun tearProgress(dragPx: Float, stubWidthPx: Float): Float =
    if (stubWidthPx <= 0f) 0f else (dragPx / stubWidthPx).coerceIn(0f, 1f)

/**
 * 松手时是否判定为「撕」。两种都能撕：
 * ① 老老实实拖过一半多；② 拖了一点但甩得很快（像撕纸一样一扯）。
 * 速度门槛同时要求拉开一点距离，避免点一下就飞出去。
 */
fun shouldTear(dragPx: Float, stubWidthPx: Float, velocityX: Float): Boolean {
    if (stubWidthPx <= 0f) return false
    val p = dragPx / stubWidthPx
    return p >= 0.55f || (p >= 0.18f && velocityX >= 900f)
}

/** 撕下来的票根在票箱里的倾斜角：稳定在 -2.4° ~ 2.4°，同一个 id 永远同一个角度 */
fun ticketTilt(id: String): Float {
    val h = (id.hashCode() and 0x7FFFFFFF) % 1000
    return -2.4f + h / 1000f * 4.8f
}
