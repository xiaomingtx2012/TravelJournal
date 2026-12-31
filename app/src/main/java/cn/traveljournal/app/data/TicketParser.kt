package cn.traveljournal.app.data

import java.time.LocalDate
import java.time.Month
import java.util.Locale

/**
 * 从图片 OCR 出来的文字里，认出这是一张什么票、坐的是哪一班。
 *
 * 纯函数，不碰 Android，方便直接写单元测试。识别规则面向三类常见票面：
 * 12306 订单截图 / 纸质火车票、登机牌 / 航旅纵横截图、12306 购票短信。
 * 认不准的字段一律返回 null，交给上层用联网查询或用户自己补，宁缺毋滥。
 */
data class ParsedTicket(
    val type: String,              // "flight" 或 "train"
    val number: String,            // 航班号 MU5101 / 车次 G1373，已去空格转大写
    val date: String? = null,      // yyyy-MM-dd
    val departTime: String? = null,// HH:mm
    val arriveTime: String? = null,// HH:mm
    val fromText: String? = null,  // 站名 / 机场名 / 机场三字码
    val toText: String? = null,
    val seat: String? = null,      // 05车12A号 / 12A
)

object TicketParser {

    private val TRAIN_RE = Regex("(?<![A-Za-z0-9])([GDCZTKYSL])\\s?(\\d{1,4})(?![0-9])")
    private val FLIGHT_RE = Regex("(?<![A-Z0-9])([A-Z0-9]{2})\\s?(\\d{2,4})(?![0-9])")

    /** 常见航司二字码，挡掉 T2 / G5 之外的随机两字符 */
    private val AIRLINES = setOf(
        "CA", "MU", "CZ", "HU", "ZH", "MF", "SC", "FM", "3U", "9C", "HO", "G5", "EU", "KN",
        "NS", "QW", "TV", "PN", "AQ", "RY", "GJ", "JD", "BK", "DR", "LT", "OQ", "GX", "GS",
        "KY", "UQ", "Y8", "GY", "A6", "GT", "GJ", "FU", "JR", "VD", "XA", "BK", "T5",
        // 常见国际航司
        "AA", "DL", "UA", "BA", "AF", "LH", "KL", "SQ", "CX", "JL", "NH", "KE", "OZ", "TG",
        "EK", "QR", "TK", "ET", "AC", "NZ", "QF", "AY", "SK", "IB", "AZ", "LO", "OS", "LX",
        "SN", "TP", "A3", "SU", "S7", "PR", "MH", "GA", "CI", "BR", "VN", "D7", "AK", "JQ",
        "VA", "AS", "B6", "WN", "F9", "HA", "UK", "IX", "6E", "AI", "SG", "UK", "J9", "KU",
        "MS", "SA", "AT", "RJ", "LY", "EI", "FI", "DY", "VY", "FR", "U2", "EW", "DE", "X3",
    )

    /** 常见机场三字码（国内为主 + 常见国际口岸），用于把三字码与普通英文词区分开 */
    private val AIRPORT_CODES = setOf(
        "PVG", "SHA", "PEK", "PKX", "CAN", "SZX", "CTU", "TFU", "CKG", "HGH", "XIY", "WUH",
        "NKG", "KMG", "CSX", "XMN", "TAO", "TSN", "HAK", "SYX", "HRB", "SHE", "DLC", "CGO",
        "TNA", "FOC", "NNG", "KWE", "TYN", "SJW", "CGQ", "LHW", "HET", "INC", "URC", "LXA",
        "KWL", "ZUH", "SWA", "JJN", "WNZ", "NGB", "HFE", "XNN", "JGN", "DAT", "DLU", "LJG",
        "KHN", "YIW", "SZX", "HKG", "TPE", "MFM", "RMQ", "KHH", "NRT", "HND", "KIX", "ICN",
        "GMP", "SIN", "BKK", "DMK", "KUL", "SGN", "HAN", "MNL", "DXB", "DOH", "IST", "LHR",
        "CDG", "FRA", "AMS", "LAX", "JFK", "SFO", "SEA", "ORD", "YVR", "SYD", "MEL", "AKL",
        "SVO", "MAD", "BCN", "FCO", "MUC", "ZRH", "VIE", "CPH", "ARN", "HEL", "WAW", "PRG",
    )

    /** 三字码扫描时的停用词：票面上常见的英文单词，不是机场 */
    private val CODE_STOP = setOf(
        "GATE", "SEAT", "TIME", "DATE", "FROM", "FLGT", "CLAS", "ECON", "BOAR", "DEPT",
        "ARRI", "TICK", "NAME", "PASS", "ZONE", "ROW", "NO", "AND", "THE", "FOR", "YOU",
        "AIR", "PORT", "LINE", "TERM", "ZONE", "SEAT", "BAG", "CAR", "BUS", "TRA", "REG",
        "SEC", "MIN", "HRS", "AM", "PM", "ETD", "ETA", "VIP", "SMS", "APP", "PDF", "PNG",
        "JPG", "YES", "NOT", "ALL", "ONE", "TWO", "NEW", "OLD", "TOP", "END", "WAY", "DAY",
    )

    private val TRAIN_WORDS = listOf(
        "次", "车次", "车厢", "硬座", "硬卧", "软卧", "二等座", "一等座", "商务座", "候车",
        "检票口", "站台", "铁路", "12306", "火车", "高铁", "动车", "列车",
    )
    private val FLIGHT_WORDS = listOf(
        "航班", "登机", "值机", "航站楼", "机场", "登机牌", "登机口", "登机时间", "起飞",
        "AIRPORT", "BOARDING", "GATE", "FLIGHT", "SEAT", "TERMINAL", "DEPARTURE", "ARRIVAL",
    )

    private data class Cand(val type: String, val number: String, val score: Int, val at: Int)

    fun parse(lines: List<String>, today: LocalDate = LocalDate.now()): ParsedTicket? {
        val text = lines.joinToString("\n").replace('\u00A0', ' ').replace('，', ',')
        if (text.isBlank()) return null
        val upper = text.uppercase(Locale.ROOT)

        val cands = trainCandidates(upper) + flightCandidates(upper)
        if (cands.isEmpty()) return null

        // 票面上下文的倾向分：火车票常见「次 / 二等座 / 候车」，登机牌常见「登机 / 航站楼 / 登机口」
        val textUpper = upper
        val trainHint = TRAIN_WORDS.count { textUpper.contains(it) } +
            (if (textUpper.contains("开") && textUpper.contains("到")) 1 else 0)
        val flightHint = FLIGHT_WORDS.count { textUpper.contains(it) } +
            (if (textUpper.contains("起飞")) 1 else 0)
        val scored = cands.map {
            val bonus = if (it.type == "train") trainHint * 3 else flightHint * 3
            it.copy(score = it.score + bonus)
        }
        val best = scored.maxWithOrNull(compareBy<Cand> { it.score }.thenByDescending { it.at })
            ?: return null
        // 分数太低的候选（只有形似，没有任何上下文）不认
        if (best.score < 8) return null

        val type = best.type
        val date = parseDate(upper, today)
        val times = parseTimes(upper)
        var sites = if (type == "flight") parseAirports(text) else parseTrainStations(text, lines)
        // 车次和两个站名挤在同一行、又没有「开/到」时（如「上海虹桥 G1373 成都东」），
        // 就按车次所在行里的两段中文来定起终点
        if (type == "train" && sites.first == null && sites.second == null) {
            val numberLine = lines.firstOrNull { it.contains(best.number, ignoreCase = true) }
            if (numberLine != null) {
                val segs = Regex("[\\u4e00-\\u9fa5]{2,8}").findAll(numberLine)
                    .map { it.value }
                    .filter { looksLikeStation(it) }
                    .distinct()
                    .toList()
                if (segs.size >= 2) sites = stripStation(segs[0]) to stripStation(segs[1])
            }
        }
        val seat = if (type == "flight") parseFlightSeat(upper) else parseTrainSeat(upper)

        return ParsedTicket(
            type = type,
            number = best.number,
            date = date,
            departTime = times.first,
            arriveTime = times.second,
            fromText = sites.first,
            toText = sites.second,
            seat = seat,
        )
    }

    /* ---------------- 编号 ---------------- */

    private fun trainCandidates(upper: String): List<Cand> {
        val out = mutableListOf<Cand>()
        for (m in TRAIN_RE.findAll(upper)) {
            val letter = m.groupValues[1]
            val digits = m.groupValues[2]
            val start = m.range.first
            val end = m.range.last + 1
            val before = upper.substring(maxOf(0, start - 6), start)
            val after = upper.substring(end, minOf(upper.length, end + 7))

            // 「T2 航站楼」「D12 登机口」这类不是车次
            if (after.startsWith("航站楼") || after.startsWith("航站") || after.startsWith("楼") ||
                after.startsWith("层") || after.startsWith("号门") || after.startsWith("区") ||
                after.startsWith("航站区")
            ) continue
            if (before.endsWith("登机口") || before.endsWith("登机") || before.endsWith("检票口") ||
                before.endsWith("座位") || before.endsWith("车厢") || before.endsWith("GATE") ||
                before.endsWith("SEAT") || before.endsWith("号")
            ) continue

            var score = 6
            if (after.startsWith("次")) score += 40
            if (before.contains("车次")) score += 24
            if (isAloneOnLine(upper, m.value)) score += 10
            if (after.startsWith("开") || after.startsWith("到") || after.startsWith("发")) score += 8
            // T/C/D/G + 一位数字很容易和「T2 航站楼」「D1 登机口」撞，压低
            if (digits.length == 1) score -= 12
            if (letter == "T" && digits.length == 1) score -= 8
            out += Cand("train", letter + digits, score, start)
        }
        return out
    }

    private fun flightCandidates(upper: String): List<Cand> {
        val out = mutableListOf<Cand>()
        for (m in FLIGHT_RE.findAll(upper)) {
            val prefix = m.groupValues[1]
            val digits = m.groupValues[2]
            if (prefix !in AIRLINES) continue
            val start = m.range.first
            val end = m.range.last + 1
            val before = upper.substring(maxOf(0, start - 6), start)
            val after = upper.substring(end, minOf(upper.length, end + 6))
            if (before.endsWith("GATE") || before.endsWith("SEAT") || before.endsWith("登机口")) continue
            if (after.startsWith("航站楼") || after.startsWith("层")) continue

            var score = 16
            if (digits.length >= 3) score += 10 else score -= 12
            if (isAloneOnLine(upper, m.value)) score += 8
            // 航班号后面常跟「次」是火车，压一下
            if (after.startsWith("次")) score -= 30
            out += Cand("flight", prefix + digits, score, start)
        }
        return out
    }

    private fun isAloneOnLine(upper: String, token: String): Boolean =
        upper.lineSequence().any { it.trim() == token || it.trim() == token.replace(" ", "") }

    /* ---------------- 日期 ---------------- */

    private val FULL_DATE = Regex("(20\\d{2})\\s*[-/.年]\\s*(\\d{1,2})\\s*[-/.月]\\s*(\\d{1,2})\\s*[日号]?")
    private val MD_DATE = Regex("(?<!\\d)(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*[日号]")
    private val SLASH_DATE = Regex("(?<![\\d.])(\\d{1,2})\\s*[/-]\\s*(\\d{1,2})(?![\\d.])")
    private val EN_DATE = Regex("(?<!\\d)(\\d{1,2})\\s*(JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC)[A-Z]*\\.?\\s*(20\\d{2}|\\d{2})?")
    private val EN_MONTHS = mapOf(
        "JAN" to 1, "FEB" to 2, "MAR" to 3, "APR" to 4, "MAY" to 5, "JUN" to 6,
        "JUL" to 7, "AUG" to 8, "SEP" to 9, "OCT" to 10, "NOV" to 11, "DEC" to 12,
    )

    private fun parseDate(upper: String, today: LocalDate): String? {
        // 1) 带年份的完整日期
        FULL_DATE.find(upper)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            safeDate(y, mo, d)?.let { return it.toString() }
        }
        // 2) 「12月31日」——12306 最常见
        MD_DATE.find(upper)?.let { m ->
            val mo = m.groupValues[1].toInt()
            val d = m.groupValues[2].toInt()
            return inferYear(today, mo, d)?.toString()
        }
        // 3) 「31DEC」「31 DEC 26」——登机牌
        EN_DATE.find(upper)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = EN_MONTHS[m.groupValues[2]] ?: return@let
            val yy = m.groupValues[3]
            if (yy.isNotBlank()) {
                val y = yy.toInt().let { if (it < 100) 2000 + it else it }
                safeDate(y, mo, d)?.let { return it.toString() }
            } else {
                inferYear(today, mo, d)?.let { return it.toString() }
            }
        }
        // 4) 「12/31」「12-31」——最后兜底，容易和票价/座位混淆，只认合法日期
        SLASH_DATE.findAll(upper).forEach { m ->
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            // 月份在前：12/31
            if (a in 1..12 && b in 1..31) inferYear(today, a, b)?.let { return it.toString() }
        }
        return null
    }

    /**
     * 只有月日：在去年、今年、明年里挑离今天最近的那一天。
     * 12 月 31 日买到 1 月 2 日的票、或者 1 月 2 日翻到 12 月 31 日的旧票，都能落到正确年份。
     */
    private fun inferYear(today: LocalDate, month: Int, day: Int): LocalDate? {
        val candidates = listOf(today.year - 1, today.year, today.year + 1).mapNotNull {
            safeDate(it, month, day)
        }
        return candidates.minByOrNull {
            kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(today, it))
        }
    }

    private fun safeDate(y: Int, m: Int, d: Int): LocalDate? =
        runCatching { LocalDate.of(y, m, d) }.getOrNull()

    /* ---------------- 时刻 ---------------- */

    private val TIME_RE = Regex("(?<!\\d)(\\d{1,2})\\s*[:：]\\s*(\\d{2})(?!\\d)")

    private data class Hit(val hh: Int, val mm: Int, val at: Int, val after: String, val before: String)

    /** 返回（出发时刻, 到达时刻），格式 HH:mm */
    private fun parseTimes(upper: String): Pair<String?, String?> {
        val hits = TIME_RE.findAll(upper).mapNotNull { m ->
            val hh = m.groupValues[1].toInt()
            val mm = m.groupValues[2].toInt()
            if (hh !in 0..23 || mm !in 0..59) return@mapNotNull null
            val start = m.range.first
            val end = m.range.last + 1
            Hit(
                hh, mm, start,
                upper.substring(end, minOf(upper.length, end + 6)).trimStart(),
                upper.substring(maxOf(0, start - 12), start).trimEnd(),
            )
        }.toList()
        if (hits.isEmpty()) return null to null

        var depart: String? = null
        var arrive: String? = null
        val rest = mutableListOf<String>()

        for (h in hits) {
            val t = "%02d:%02d".format(h.hh, h.mm)
            val b = h.before
            val a = h.after
            when {
                // 「07:05开」「08:30 起飞」「08:30 DEPARTURE」
                a.startsWith("开") || a.startsWith("发") || a.startsWith("起飞") ||
                    b.endsWith("起飞") || b.endsWith("出发") || b.endsWith("DEPART") ||
                    b.endsWith("DEPARTURE") || b.endsWith("TAKEOFF") || b.endsWith("ETD") ->
                    if (depart == null) depart = t else rest += t

                // 「13:34 到」「13:34 到达」「ARRIVAL 13:34」
                a.startsWith("到") || a.startsWith("达") || a.startsWith("抵达") ||
                    b.endsWith("到达") || b.endsWith("抵达") || b.endsWith("落地") ||
                    b.endsWith("ARRIV") || b.endsWith("ARRIVAL") || b.endsWith("ETA") ->
                    if (arrive == null) arrive = t else rest += t

                // 登机时间不是起飞时间，别拿来凑数
                b.endsWith("登机") || b.endsWith("BOARD") || b.endsWith("BOARDING") -> Unit

                else -> rest += t
            }
        }
        // 没有任何关键字时，按出现顺序：先出发后到达
        if (depart == null && rest.isNotEmpty()) depart = rest.removeAt(0)
        if (arrive == null && rest.isNotEmpty()) arrive = rest.removeAt(0)
        if (depart != null && arrive == depart) arrive = null
        return depart to arrive
    }

    /* ---------------- 站点 ---------------- */

    private fun stripStation(raw: String): String =
        raw.trim().removeSuffix("火车站").removeSuffix("高铁站").removeSuffix("站").trim()

    private val ST_JOIN = Regex("([\\u4e00-\\u9fa5]{2,10})\\s*(?:→|—|–|至|飞往|前往)\\s*([\\u4e00-\\u9fa5]{2,10})")
    private val ST_DASH = Regex("([\\u4e00-\\u9fa5]{2,10})\\s*-\\s*([\\u4e00-\\u9fa5]{2,10})")
    private val ST_STATION = Regex("([\\u4e00-\\u9fa5]{2,10})站")
    private val ST_OPEN = Regex("([\\u4e00-\\u9fa5]{2,10})\\s*\\d{1,2}[:：]\\d{2}\\s*开")
    private val ST_OPEN2 = Regex("\\d{1,2}[:：]\\d{2}\\s*([\\u4e00-\\u9fa5]{2,10})\\s*开")
    private val ST_ARRIVE = Regex("([\\u4e00-\\u9fa5]{2,10})\\s*\\d{1,2}[:：]\\d{2}\\s*到")
    private val ST_ARRIVE2 = Regex("\\d{1,2}[:：]\\d{2}\\s*([\\u4e00-\\u9fa5]{2,10})\\s*到")
    private val CN_JOIN_WORD = Regex("([\\u4e00-\\u9fa5]{2,10})\\s*(?:到|往)\\s*([\\u4e00-\\u9fa5]{2,10})站?")

    private fun parseTrainStations(text: String, lines: List<String>): Pair<String?, String?> {
        val (baseFrom, baseTo) = parseTrainStationsText(text)
        if (baseFrom != null && baseTo != null) return baseFrom to baseTo

        // 12306 的版式常把站名和时间拆成两行：
        //   上海虹桥
        //   07:05开
        // 这里按「时间行 + 相邻中文行」再找一遍
        var from = baseFrom
        var to = baseTo
        for ((i, raw) in lines.withIndex()) {
            val line = raw.trim()
            if (!TIME_RE.containsMatchIn(line)) continue
            if (from == null && (line.contains("开") || line.contains("出发"))) {
                stationNear(line, i, lines)?.let { from = it }
            }
            if (to == null && (line.contains("到") || line.contains("抵达"))) {
                stationNear(line, i, lines)?.let { to = it }
            }
        }
        if (from == null || to == null) {
            val pure = lines.mapNotNull { l ->
                val t = l.trim()
                if (looksLikeStation(t)) stripStation(t) else null
            }
            if (from == null) from = pure.firstOrNull { it != to }
            if (to == null) to = pure.firstOrNull { it != from }
        }
        return from to to
    }

    /** 票面上常见的非站名短词结尾（座位席别、票务状态、证件等） */
    private val STATION_NOISE = listOf(
        "座", "票", "口", "室", "次", "号", "人", "元", "付", "签", "车", "厢", "台", "区",
        "层", "楼", "日", "月", "年", "程", "单", "价", "证", "发", "达", "点", "间", "期",
        "行", "情", "细", "款", "务", "态", "途", "厅", "窗", "座", "别", "等",
    )

    private fun looksLikeStation(name: String): Boolean {
        val n = name.trim()
        if (n.length !in 2..8) return false
        if (n.any { it !in '\u4e00'..'\u9fa5' }) return false
        if (STATION_NOISE.any { n.endsWith(it) }) return false
        return true
    }

    /** 时间行里自带的站名，或者它上下紧挨着的纯中文行 */
    private fun stationNear(line: String, index: Int, lines: List<String>): String? {
        Regex("^([\\u4e00-\\u9fa5]{2,10})").find(line)?.groupValues?.get(1)?.let {
            if (looksLikeStation(it)) return stripStation(it)
        }
        for (d in intArrayOf(-1, 1)) {
            val j = index + d
            if (j !in lines.indices) continue
            val cand = lines[j].trim()
            if (looksLikeStation(cand)) return stripStation(cand)
        }
        return null
    }

    private fun parseTrainStationsText(text: String): Pair<String?, String?> {
        // 明确标了「X 07:05开」和「Y 13:34到」的，最可信
        val openStation = ST_OPEN.find(text)?.groupValues?.get(1)
            ?: ST_OPEN2.find(text)?.groupValues?.get(1)
        val arriveStation = ST_ARRIVE.find(text)?.groupValues?.get(1)
            ?: ST_ARRIVE2.find(text)?.groupValues?.get(1)
        if (openStation != null && arriveStation != null) {
            val a = stripStation(openStation)
            val b = stripStation(arriveStation)
            if (a.isNotBlank() && b.isNotBlank() && a != b) return a to b
        }

        // 「上海虹桥 → 成都东」/「上海虹桥 至 成都东」
        ST_JOIN.find(text)?.let { m ->
            val a = stripStation(m.groupValues[1])
            val b = stripStation(m.groupValues[2])
            if (a.isNotBlank() && b.isNotBlank() && a != b) return a to b
        }
        ST_DASH.find(text)?.let { m ->
            val a = stripStation(m.groupValues[1])
            val b = stripStation(m.groupValues[2])
            if (a.isNotBlank() && b.isNotBlank() && a != b) return a to b
        }
        CN_JOIN_WORD.find(text)?.let { m ->
            val a = stripStation(m.groupValues[1])
            val b = stripStation(m.groupValues[2])
            if (a.isNotBlank() && b.isNotBlank() && a != b) return a to b
        }

        // 纸质票：「上海虹桥站」「成都东站」按出现顺序
        val names = mutableListOf<Pair<Int, String>>()
        ST_STATION.findAll(text).forEach { m ->
            val n = stripStation(m.groupValues[1])
            if (n.length in 2..8) names += m.range.first to n
        }
        if (openStation != null) names += 0 to stripStation(openStation)
        if (arriveStation != null) names += 1 to stripStation(arriveStation)

        val ordered = names.sortedBy { it.first }.map { it.second }
            .filter { it.isNotBlank() }
            .distinct()
        if (ordered.size >= 2) {
            // 若正好是「开」「到」两个，优先用它们
            if (openStation != null && arriveStation != null) {
                return stripStation(openStation) to stripStation(arriveStation)
            }
            return ordered[0] to ordered[1]
        }
        if (openStation != null) return stripStation(openStation) to null
        if (arriveStation != null) return null to stripStation(arriveStation)
        if (ordered.size == 1) return ordered[0] to null
        return null to null
    }

    private val CITY_TERMINAL = Regex("([\\u4e00-\\u9fa5]{2,8})\\s*T\\s?[1-3](?![0-9])")
    private val CITY_AIRPORT = Regex("([\\u4e00-\\u9fa5]{2,10})(?:国际)?机场")
    private val CODE_RE = Regex("(?<![A-Z0-9])([A-Z]{3})(?![A-Z0-9])")

    private fun parseAirports(text: String): Pair<String?, String?> {
        val upper = text.uppercase(Locale.ROOT)

        val cn = mutableListOf<Pair<Int, String>>()
        // 「上海虹桥 T2」——航站楼标得最明确
        CITY_TERMINAL.findAll(text).forEach { m ->
            val n = m.groupValues[1].trim()
            if (n.length in 2..8) cn += m.range.first to n
        }
        // 「上海浦东国际机场」
        CITY_AIRPORT.findAll(text).forEach { m ->
            val n = m.groupValues[1].trim()
            if (n.length in 2..8) cn += m.range.first to n
        }
        // 「上海虹桥 — 成都天府」
        val joined = mutableListOf<Pair<Int, String>>()
        ST_JOIN.findAll(text).forEach { m ->
            val a = m.groupValues[1].trim()
            val b = m.groupValues[2].trim()
            if (a.length in 2..8 && b.length in 2..8) {
                joined += m.range.first to a
                joined += (m.range.last) to b
            }
        }

        if (cn.size >= 2) return pickTwo(cn)
        if (joined.size >= 2) return pickTwo(joined)

        // 三字码：「PVG → CTU」或「SHA 上海虹桥」
        val codes = mutableListOf<Pair<Int, String>>()
        CODE_RE.findAll(upper).forEach { m ->
            val c = m.groupValues[1]
            if (c in CODE_STOP) return@forEach
            if (c in AIRPORT_CODES) codes += m.range.first to c
        }
        if (codes.size >= 2) return pickTwo(codes)

        // 混着来：中文名 + 三字码，按出现顺序
        val mixed = (cn + codes).sortedBy { it.first }
        if (mixed.size >= 2) return pickTwo(mixed)
        if (cn.size == 1) return cn[0].second to null
        if (codes.size == 1) return codes[0].second to null
        if (joined.size == 1) return joined[0].second to null
        return null to null
    }

    /** 按出现顺序取两个，去掉同名重复 */
    private fun pickTwo(hits: List<Pair<Int, String>>): Pair<String?, String?> {
        val ordered = hits.sortedBy { it.first }.map { it.second }.distinct()
        return ordered.getOrNull(0) to ordered.getOrNull(1)
    }

    /* ---------------- 座位 ---------------- */

    private val TRAIN_SEAT1 = Regex("(\\d{1,2})\\s*车\\s*(\\d{1,3})\\s*([A-F])?\\s*号")
    private val TRAIN_SEAT2 = Regex("(\\d{1,2})\\s*车\\s*(\\d{1,3})\\s*([A-F])?(?![0-9A-Z])")
    private val FLIGHT_SEAT = Regex("(?:座位|SEAT)\\s*[:：]?\\s*(\\d{1,2}\\s?[A-F])(?![A-Z0-9])")

    private fun parseTrainSeat(upper: String): String? {
        (TRAIN_SEAT1.find(upper) ?: TRAIN_SEAT2.find(upper))?.let { m ->
            val car = m.groupValues[1].padStart(2, '0')
            val no = m.groupValues[2]
            val letter = m.groupValues[3]
            return buildString {
                append(car).append("车").append(no)
                if (letter.isNotBlank()) append(letter)
                append("号")
            }
        }
        return null
    }

    private fun parseFlightSeat(upper: String): String? {
        FLIGHT_SEAT.find(upper)?.let { m ->
            return m.groupValues[1].replace(" ", "")
        }
        return null
    }
}
