package com.meowvoice.app.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class TextTest {
    @Test
    fun `日本語の間の空白を取り除く`() {
        assertEquals("牛乳と卵を買う。", Spaces.clean("牛乳 と 卵 を 買 う。"))
        assertEquals("1月12日の午後2時から。", Spaces.clean("1 月12 日 の 午後 2 時 から。"))
        assertEquals("New Yorkへ行く", Spaces.clean(" New York へ 行く "))
        assertEquals("", Spaces.clean("   "))
    }

    @Test
    fun `漢数字は長さの前だけ算用数字にする`() {
        assertEquals("一緒に3分", Numerals.toDigits("一緒に三分"))
        assertEquals("100秒", Numerals.toDigits("百秒"))
        assertEquals("1200分", Numerals.toDigits("千二百分"))
        assertEquals("十分だ", Numerals.toDigits("十分だ"))
        assertEquals("10分", Numerals.toDigits("１０分"))
    }

    @Test
    fun `長さの書き方`() {
        assertEquals("3分", Durations.label(180))
        assertEquals("1時間30分", Durations.label(5400))
        assertEquals("1分30秒", Durations.label(90))
        assertEquals("45秒", Durations.label(45))
    }

    @Test
    fun `残り時間と録音の長さ`() {
        assertEquals("02:41", Formats.remaining(161_000))
        assertEquals("02:41", Formats.remaining(160_200))
        assertEquals("00:00", Formats.remaining(-5))
        assertEquals("1:02:05", Formats.remaining(3_725_000))
        assertEquals("0:07", Formats.length(7_900))
        assertEquals("1:05", Formats.length(65_000))
    }
}
