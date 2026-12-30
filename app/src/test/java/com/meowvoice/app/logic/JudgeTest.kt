package com.meowvoice.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JudgeTest {
    /** タイマーの指示の台本を、音声認識が文字にした形 */
    private val commands = listOf(
        "三分タイマー" to (180 to ""),
        "五分タイマー" to (300 to ""),
        "十分タイマー" to (600 to ""),
        "一分タイマー" to (60 to ""),
        "三十秒タイマー" to (30 to ""),
        "タイマー三分" to (180 to ""),
        "三分計って" to (180 to ""),
        "七分たったら教えて" to (420 to ""),
        "十五分後に鳴らして" to (900 to ""),
        "カップ麺のタイマー三分" to (180 to "カップ麺"),
        "パスタのタイマー八分" to (480 to "パスタ"),
        "洗濯のタイマー四十五分" to (2700 to "洗濯"),
        "お風呂のタイマー二十分" to (1200 to "お風呂"),
        "一時間タイマー" to (3600 to ""),
        "一時間半のタイマー" to (5400 to ""),
        "二時間のタイマーをかけて" to (7200 to ""),
        "一分三十秒タイマー" to (90 to ""),
        "二分半タイマー" to (150 to ""),
        "九十秒タイマー" to (90 to ""),
        "四十五秒計って" to (45 to ""),
        "四分タイマーお願い" to (240 to ""),
        "六分でタイマー" to (360 to ""),
        "十二分タイマー" to (720 to ""),
        "二十五分の集中タイマー" to (1500 to "集中"),
        "ゆで卵のタイマー十一分" to (660 to "ゆで卵"),
        "一時間二十分タイマー" to (4800 to ""),
        "八分後に教えて" to (480 to ""),
        "四十分タイマーをセットして" to (2400 to ""),
        "百秒タイマー" to (100 to ""),
        "十七分タイマー" to (1020 to ""),
    )

    @Test
    fun `台本の指示30件はすべてタイマーになる`() {
        for ((text, expected) in commands) {
            val result = Judge.judge(text) as? Judgement.Timer
            assertEquals(text, expected, result?.let { it.seconds to it.name })
        }
    }

    @Test
    fun `ほかの言い方`() {
        assertEquals(480 to "パスタ", timer("パスタ8分タイマー"))
        assertEquals(180 to "", timer("えーと、3分タイマー。"))
        assertEquals(1800 to "洗濯", timer("洗濯30分タイマー"))
    }

    @Test
    fun `迷うものと文はメモにする`() {
        val memos = listOf(
            "十分",
            "三分",
            "三分ゆでてから塩を小さじ一杯入れる",
            "会議は三十分で終わった次は一月十二日の午後二時から",
            "歯医者の予約は来週の木曜日十時十五分です",
            "タイマーを三分にするのを忘れた",
            "それで十分だと思う",
            "三分タイマーと五分タイマー",
            "牛乳と卵と食パンを買って帰る",
            "洗濯30分",
        )
        for (text in memos) assertEquals(text, Judgement.Memo, Judge.judge(text))
    }

    @Test
    fun `タイマーにする操作を出すメモ`() {
        assertEquals(600, Judge.suggestion("10分。"))
        assertEquals(180, Judge.suggestion("3分茹でてから塩小さじ一杯入れる。"))
        assertEquals(180, Judge.suggestion("3分ゆでてから塩を入れる"))
    }

    @Test
    fun `過ぎたことや長さのないメモには出さない`() {
        assertNull(Judge.suggestion("会議は30分で終わった。次は1月12日の午後2時から。"))
        assertNull(Judge.suggestion("歯医者の予約は来週の木曜日10時15分です。"))
        assertNull(Judge.suggestion("帰りに牛乳と卵を買う。あと電池。"))
        assertNull(Judge.suggestion("それで十分だと思う"))
    }

    private fun timer(text: String) = (Judge.judge(text) as? Judgement.Timer)?.let { it.seconds to it.name }
}
