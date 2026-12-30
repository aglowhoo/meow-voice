package com.meowvoice.app.logic

/** 話したことが、タイマーの指示かどうか */
sealed interface Judgement {
    /** はっきりタイマーの指示。command は、数字をそろえて句読点を除いた文 */
    data class Timer(val seconds: Int, val name: String, val command: String) : Judgement

    /** メモにする */
    data object Memo : Judgement
}

/** 規則で判定する。迷ったらメモにする（仕様「話すボタンと録音」） */
object Judge {
    private val punctuation = Regex("""[\s、。，．,.!?！？「」]""")
    private val filler = Regex("""^(?:えーと|えっと|えーっと|えー|あのー|あの|じゃあ|じゃ|では|はい|ねえ)+""")

    private const val PLEASE = """(?:ください|下さい|くれる|くれ|ね|よ)?"""
    private const val TAIL =
        """(?:を)?(?:お願いします|お願いいたします|お願い|セットして|セット|して|かけて|スタート|開始して|開始|始めて|はじめて)?$PLEASE"""

    /** 「3分タイマー」「25分の集中タイマー」「6分でタイマー」 */
    private val timerAfter = Regex("""^(?:間)?(?:だけ)?(?:(?:の|で)(?:(.{1,8}?)の?)??)?タイマー$TAIL$""")

    /** 「3分はかって」 */
    private val measureAfter = Regex("""^(?:間)?(?:だけ)?(?:はかって|測って|計って|図って|量って)$PLEASE$""")

    /** 「7分たったら教えて」「15分後に鳴らして」 */
    private val notifyAfter = Regex(
        """^(?:間)?(?:たったら|経ったら|後に|後で|したら)(?:教えて|知らせて|お知らせして|鳴らして|呼んで)$PLEASE$""",
    )

    /** 長さの後ろに何もない（か「お願い」などだけ）。前に「タイマー」があるときだけ指示にする */
    private val nothingAfter = Regex("""^(?:間)?(?:で)?$TAIL$""")

    /** 長さの前：「パスタのタイマー」「タイマー」「パスタ」 */
    private val before = Regex("""^(.*?)の?(タイマー)?(?:を|は|で)?$""")

    /** これが入る前置きは名前ではなく文。メモにする */
    private val sentenceLike = Regex("""(?:から|まで|って|した|する|ない|ます|です)|[はがをにへ]""")

    private const val MAX_NAME = 10

    fun normalize(text: String): String =
        Numerals.toDigits(text.replace(punctuation, "")).replace(filler, "")

    fun judge(text: String): Judgement {
        val command = normalize(text)
        val durations = Durations.findAll(command)
        val duration = durations.singleOrNull() ?: return Judgement.Memo

        val head = before.matchEntire(command.substring(0, duration.range.first)) ?: return Judgement.Memo
        var name = head.groupValues[1]
        val keywordBefore = head.groupValues[2].isNotEmpty()
        val rest = command.substring(duration.range.last + 1)

        val timer = timerAfter.matchEntire(rest)
        val accepted = when {
            timer != null -> {
                if (name.isEmpty()) name = timer.groupValues[1]
                true
            }
            measureAfter.matches(rest) || notifyAfter.matches(rest) -> true
            else -> keywordBefore && nothingAfter.matches(rest)
        }
        if (!accepted || name.length > MAX_NAME || sentenceLike.containsMatchIn(name)) return Judgement.Memo
        return Judgement.Timer(duration.seconds, name, command)
    }

    private val sentenceEnd = Regex("""[。！？!?\n]""")
    private val past = Regex("""(?:た|だ|でした|ました)$""")
    private const val MAX_SUGGEST_SENTENCE = 30

    /**
     * メモに「○分のタイマーにする」を出すときの長さ。
     * 長さが入った短い文で、過ぎたことを話していないときに出す
     */
    fun suggestion(text: String): Int? {
        for (sentence in text.split(sentenceEnd)) {
            val s = normalize(sentence)
            if (s.length > MAX_SUGGEST_SENTENCE || past.containsMatchIn(s)) continue
            val found = Durations.findAll(s)
            if (found.isNotEmpty()) return found.first().seconds
        }
        return null
    }
}
