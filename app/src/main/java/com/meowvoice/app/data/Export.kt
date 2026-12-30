package com.meowvoice.app.data

import java.io.File
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import com.meowvoice.app.logic.Formats

/** 録音と文字を1つの zip に書き出す：メモ.txt と、audio/ の録音。声の指示の履歴は入れない */
object Export {
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")
    private val shown = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    /** zip の中の録音の名前。同じ秒のメモは番号を付けて分ける。[memos] の順に返す */
    fun audioNames(memos: List<Memo>, zone: ZoneId): List<String> {
        val used = mutableSetOf<String>()
        return memos.map { memo ->
            val base = stamp.format(Instant.ofEpochMilli(memo.created).atZone(zone))
            val extension = memo.audio.substringAfterLast('.')
            var name = "audio/$base.$extension"
            var n = 2
            while (!used.add(name)) name = "audio/${base}_${n++}.$extension"
            name
        }
    }

    fun text(memos: List<Memo>, zone: ZoneId): String {
        val names = audioNames(memos, zone)
        return memos.indices.joinToString("\n") { i ->
            val memo = memos[i]
            val date = shown.format(Instant.ofEpochMilli(memo.created).atZone(zone))
            "$date　${Formats.length(memo.durationMs)}　${names[i]}\n${memo.text}\n"
        }
    }

    fun write(out: OutputStream, memos: List<Memo>, audio: (String) -> File, zone: ZoneId = ZoneId.systemDefault()) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("メモ.txt"))
            zip.write(text(memos, zone).toByteArray())
            zip.closeEntry()
            audioNames(memos, zone).forEachIndexed { i, name ->
                val file = audio(memos[i].audio)
                if (!file.exists()) return@forEachIndexed
                zip.putNextEntry(ZipEntry(name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun fileName(now: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        "MeowVoice_${DateTimeFormatter.ofPattern("yyyyMMdd").format(Instant.ofEpochMilli(now).atZone(zone))}.zip"
}
