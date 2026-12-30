package com.meowvoice.app.logic

/** 文の中の「1時間20分」「2分半」のような長さ。range は、算用数字にそろえた文の中の位置 */
data class DurationMatch(val range: IntRange, val seconds: Int)

object Durations {
    private val one = """\d{1,4}(?:時間|分|秒)(?:半)?"""
    private val pattern = Regex("""$one(?:と?$one)*""")
    private val part = Regex("""(\d{1,4})(時間|分|秒)(半)?""")

    /** 「10時15分」の「15分」は時刻なので、長さにしない */
    private val clockBefore = Regex("""\d時$""")
    private val fractionAfter = Regex("""^の\d""")

    /** 版 1.0 で受け付ける長さの上限（24時間） */
    const val MAX_SECONDS = 24 * 60 * 60

    /** 引数は [Numerals.toDigits] を通した文 */
    fun findAll(text: String): List<DurationMatch> = pattern.findAll(text).mapNotNull { m ->
        if (clockBefore.containsMatchIn(text.substring(0, m.range.first))) return@mapNotNull null
        if (fractionAfter.containsMatchIn(text.substring(m.range.last + 1))) return@mapNotNull null
        var total = 0L
        for (p in part.findAll(m.value)) {
            val (number, unit, half) = p.destructured
            val size = when (unit) {
                "時間" -> 3600
                "分" -> 60
                else -> 1
            }
            total += number.toLong() * size + (if (half.isNotEmpty()) size / 2 else 0)
        }
        if (total in 1..MAX_SECONDS) DurationMatch(m.range, total.toInt()) else null
    }.toList()

    /** 「3分」「1時間30分」「90秒」のような書き方 */
    fun label(seconds: Int): String {
        val h = seconds / 3600
        val m = seconds % 3600 / 60
        val s = seconds % 60
        return buildString {
            if (h > 0) append("${h}時間")
            if (m > 0) append("${m}分")
            if (s > 0 || isEmpty()) append("${s}秒")
        }
    }
}
