package cn.traveljournal.app.ui

/** 时间输入的小工具：手打 "8:5" 也能存成 08:05 */

internal val TIME_PATTERN = Regex("^(\\d{1,2}):(\\d{1,2})$")

/** 输入过程中自动补冒号：0825 → 08:25 */
internal fun normalizeTimeInput(raw: String): String {
    val digits = raw.filter { it.isDigit() }.take(4)
    if (raw.contains(":")) {
        val parts = raw.split(":")
        val h = parts.getOrNull(0)?.filter { it.isDigit() }?.take(2).orEmpty()
        val m = parts.getOrNull(1)?.filter { it.isDigit() }?.take(2).orEmpty()
        return if (m.isEmpty()) h else "$h:$m"
    }
    return if (digits.length <= 2) digits else digits.substring(0, 2) + ":" + digits.substring(2)
}

/** 允许 H:mm / HH:mm，空串表示不填 */
internal fun isValidTime(raw: String): Boolean {
    if (raw.isBlank()) return true
    val m = TIME_PATTERN.find(raw.trim()) ?: return false
    val h = m.groupValues[1].toIntOrNull() ?: return false
    val min = m.groupValues[2].toIntOrNull() ?: return false
    return h in 0..23 && min in 0..59
}

/** 统一成 HH:mm，空串原样返回 */
internal fun padTime(raw: String): String {
    val m = TIME_PATTERN.find(raw.trim()) ?: return raw.trim()
    val h = m.groupValues[1].toIntOrNull() ?: return raw.trim()
    val min = m.groupValues[2].toIntOrNull() ?: return raw.trim()
    if (h !in 0..23 || min !in 0..59) return raw.trim()
    return "%02d:%02d".format(h, min)
}
