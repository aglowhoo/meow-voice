package com.meowvoice.app.logic

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 日本語の語の間に入った空白を取り除く */
object Spaces {
    private fun japanese(c: Char) =
        c in '\u3000'..'\u30FF' || c in '\u3400'..'\u9FFF' || c in '\uF900'..'\uFAFF' || c in '\uFF00'..'\uFFEF'

    fun clean(text: String): String {
        val t = text.trim()
        return buildString {
            var i = 0
            while (i < t.length) {
                if (!t[i].isWhitespace()) {
                    append(t[i])
                    i++
                    continue
                }
                var end = i
                while (t[end].isWhitespace()) end++
                // 英単語どうしの間の空白（"New York"）だけ残す
                val left = t[i - 1]
                val right = t[end]
                if (!japanese(left) && !japanese(right)) append(' ')
                i = end
            }
        }
    }
}

object Formats {
    /** タイマーの残り：02:41、1時間を超えると 1:02:05 */
    fun remaining(ms: Long): String {
        // 切り上げて、0 になった瞬間に鳴るようにする
        val total = (maxOf(ms, 0) + 999) / 1000
        val h = total / 3600
        val m = total % 3600 / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    /** 録音の長さ：0:07、1:05 */
    fun length(ms: Long): String {
        val total = ms / 1000
        val h = total / 3600
        val m = total % 3600 / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun time(at: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(at).atZone(zone)
        return "%d:%02d".format(t.hour, t.minute)
    }

    fun date(at: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
}
