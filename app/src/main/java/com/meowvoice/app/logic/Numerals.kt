package com.meowvoice.app.logic

/** 漢数字と全角の数字を、算用数字にそろえる。長さ（時間・分・秒）の前の数だけを変える */
object Numerals {
    private const val KANJI = "〇零一二三四五六七八九"
    private const val UNITS = "十百千"
    private val beforeUnit = Regex("[〇零一二三四五六七八九十百千]+(?=時間|時|分|秒)")

    /** 「十分だ」「十分な」は長さではなく「じゅうぶん」 */
    private val enough = Regex("^分(?=[だでなにあか])")

    fun toInt(kanji: String): Int {
        var total = 0
        var digit = 0
        for (c in kanji) {
            val unit = UNITS.indexOf(c)
            if (unit >= 0) {
                total += (if (digit == 0) 1 else digit) * intArrayOf(10, 100, 1000)[unit]
                digit = 0
            } else {
                // 〇 と 零 はどちらも 0
                digit = digit * 10 + maxOf(KANJI.indexOf(c) - 1, 0)
            }
        }
        return total + digit
    }

    fun halfWidth(text: String): String = buildString {
        for (c in text) append(if (c in '０'..'９') '0' + (c - '０') else c)
    }

    fun toDigits(text: String): String {
        val half = halfWidth(text)
        return beforeUnit.replace(half) { m ->
            val rest = half.substring(m.range.last + 1)
            if (m.value == "十" && enough.containsMatchIn(rest)) m.value else toInt(m.value).toString()
        }
    }
}
