package cn.traveljournal.app

import cn.traveljournal.app.data.TicketParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** 票面文字解析：拿真实票面版式的样本文本反复喂，保证车次、日期、时刻、站点认得准 */
class TicketParserTest {

    private val today = LocalDate.of(2026, 12, 31)

    @Test
    fun `12306 app order screenshot`() {
        val lines = listOf(
            "G1373",
            "上海虹桥 07:05开",
            "成都东 13:34到",
            "2026年12月31日 周四",
            "05车12A号 二等座",
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("train", r.type)
        assertEquals("G1373", r.number)
        assertEquals("2026-12-31", r.date)
        assertEquals("07:05", r.departTime)
        assertEquals("13:34", r.arriveTime)
        assertEquals("上海虹桥", r.fromText)
        assertEquals("成都东", r.toText)
        assertEquals("05车12A号", r.seat)
    }

    @Test
    fun `paper train ticket with station suffix and pinyin`() {
        val lines = listOf(
            "上海虹桥站",
            "Shanghai Hongqiao",
            "G1373",
            "成都东站",
            "Chengdu Dong",
            "2026年12月31日 07:05开",
            "05车12A号 二等座",
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("train", r.type)
        assertEquals("G1373", r.number)
        assertEquals("上海虹桥", r.fromText)
        assertEquals("成都东", r.toText)
        assertEquals("07:05", r.departTime)
    }

    @Test
    fun `sms notification without arrival`() {
        val lines = listOf(
            "【中国铁路】您已购12月31日G1373次5车12A号，上海虹桥站07:05开，请提前候车。"
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("train", r.type)
        assertEquals("G1373", r.number)
        assertEquals("2026-12-31", r.date)
        assertEquals("07:05", r.departTime)
        assertEquals("上海虹桥", r.fromText)
        assertNull(r.toText)
        // 5车12A号 → 规范成两位车厢
        assertEquals("05车12A号", r.seat)
    }

    @Test
    fun `chinese boarding pass with terminal`() {
        val lines = listOf(
            "MU5101",
            "上海虹桥 T2",
            "成都天府 T3",
            "2026-12-31 08:30",
            "登机口 25   座位 12A",
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("flight", r.type)
        assertEquals("MU5101", r.number)
        assertEquals("2026-12-31", r.date)
        assertEquals("08:30", r.departTime)
        assertEquals("上海虹桥", r.fromText)
        assertEquals("成都天府", r.toText)
        assertEquals("12A", r.seat)
    }

    @Test
    fun `english boarding pass prefers departure over boarding time`() {
        val lines = listOf(
            "MU 5101",
            "SHA  Shanghai Hongqiao",
            "CTU  Chengdu Tianfu",
            "31DEC",
            "GATE 25   SEAT 12A",
            "BOARDING 08:00   DEPARTURE 08:30",
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("flight", r.type)
        assertEquals("MU5101", r.number)
        assertEquals("2026-12-31", r.date)
        assertEquals("08:30", r.departTime)
        assertEquals("SHA", r.fromText)
        assertEquals("CTU", r.toText)
        assertEquals("12A", r.seat)
    }

    @Test
    fun `flight app screenshot with arrow and range`() {
        val lines = listOf(
            "2026-12-31 星期四",
            "成都天府 T2 → 上海虹桥 T2",
            "3U8888",
            "08:30 起飞   11:15 到达",
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("flight", r.type)
        assertEquals("3U8888", r.number)
        assertEquals("08:30", r.departTime)
        assertEquals("11:15", r.arriveTime)
        assertEquals("成都天府", r.fromText)
        assertEquals("上海虹桥", r.toText)
    }

    @Test
    fun `month day without year uses nearest year`() {
        val lines = listOf("D310", "上海虹桥 09:10开", "杭州东 10:05到", "1月2日")
        // 今天是 12-31，票是 1 月 2 日 → 明年
        val r = TicketParser.parse(lines, today)!!
        assertEquals("2027-01-02", r.date)

        // 今天 1 月 2 日，票是 12 月 31 日 → 去年
        val r2 = TicketParser.parse(listOf("G1373", "12月31日 07:05开"), LocalDate.of(2027, 1, 2))!!
        assertEquals("2026-12-31", r2.date)
    }

    @Test
    fun `split line 12306 layout with station above time`() {
        val lines = listOf(
            "G1373",
            "上海虹桥",
            "07:05开",
            "成都东",
            "13:34到",
            "2026年12月31日 周四",
            "二等座",
            "02车12A号",
            "已支付",
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("train", r.type)
        assertEquals("G1373", r.number)
        assertEquals("2026-12-31", r.date)
        assertEquals("07:05", r.departTime)
        assertEquals("13:34", r.arriveTime)
        assertEquals("上海虹桥", r.fromText)
        assertEquals("成都东", r.toText)
        assertEquals("02车12A号", r.seat)
    }

    @Test
    fun `station names without suffix in separate lines`() {
        val lines = listOf(
            "G1373",
            "上海虹桥",
            "成都东",
            "07:05",
            "13:34",
            "二等座",
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("上海虹桥", r.fromText)
        assertEquals("成都东", r.toText)
    }

    @Test
    fun `number and both stations on one line`() {
        val lines = listOf(
            "上海虹桥  G1373  成都东",
            "12月31日 07:05开",
            "02车12A号  二等座",
        )
        val r = TicketParser.parse(lines, today)!!
        assertEquals("train", r.type)
        assertEquals("G1373", r.number)
        assertEquals("上海虹桥", r.fromText)
        assertEquals("成都东", r.toText)
        assertEquals("2026-12-31", r.date)
    }

    @Test
    fun `no date returns null date but still parses`() {
        val lines = listOf("G1373 上海虹桥 07:05开 成都东 13:34到")
        val r = TicketParser.parse(lines, today)!!
        assertEquals("train", r.type)
        assertEquals("G1373", r.number)
        assertNull(r.date)
        assertEquals("07:05", r.departTime)
    }

    @Test
    fun `terminal T2 is not a train number`() {
        // 只有「T2 航站楼」和时刻，没有真正车次
        val lines = listOf("上海虹桥 T2航站楼", "12:30")
        assertNull(TicketParser.parse(lines, today))
    }

    @Test
    fun `irrelevant text returns null`() {
        assertNull(TicketParser.parse(listOf("今天天气不错", "2026-12-31"), today))
        assertNull(TicketParser.parse(emptyList(), today))
    }

    @Test
    fun `gate code D12 is not a train`() {
        val lines = listOf("登机口 D12", "座位 12A", "12:30")
        val r = TicketParser.parse(lines, today)
        // 没有任何航班号/车次，不应硬凑
        assertNull(r)
    }
}
