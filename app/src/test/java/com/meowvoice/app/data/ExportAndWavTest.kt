package com.meowvoice.app.data

import com.meowvoice.app.record.Wav
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.ZoneOffset
import java.util.zip.ZipInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExportAndWavTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun memo(id: Long, created: Long, audio: String, text: String) =
        Memo(id, created, 12_000, text, audio, TextState.DONE, null)

    @Test
    fun `書き出しの zip にメモと録音が入る`() {
        val audio = folder.newFile("a.m4a").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val memos = listOf(memo(2, 0, "a.m4a", "牛乳を買う。"), memo(1, 0, "gone.wav", "二つ目"))
        val out = ByteArrayOutputStream()
        Export.write(out, memos, { File(folder.root, it) }, ZoneOffset.UTC)

        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes()
            }
        }
        assertEquals(setOf("メモ.txt", "audio/1970-01-01_000000.m4a"), entries.keys)
        assertArrayEquals(audio.readBytes(), entries["audio/1970-01-01_000000.m4a"])
        assertEquals(
            "1970-01-01 00:00　0:12　audio/1970-01-01_000000.m4a\n牛乳を買う。\n\n" +
                "1970-01-01 00:00　0:12　audio/1970-01-01_000000.wav\n二つ目\n",
            entries.getValue("メモ.txt").decodeToString(),
        )
    }

    @Test
    fun `同じ秒の録音は名前を分ける`() {
        val names = Export.audioNames(listOf(memo(1, 0, "a.wav", ""), memo(2, 0, "b.wav", "")), ZoneOffset.UTC)
        assertEquals(listOf("audio/1970-01-01_000000.wav", "audio/1970-01-01_000000_2.wav"), names)
    }

    @Test
    fun `書きかけの録音に長さを入れて読める`() {
        val file = folder.newFile("rec.part")
        // 先頭は空のまま、16000 サンプル（1秒）と半端な1バイト
        file.writeBytes(ByteArray(Wav.HEADER) + ByteArray(32_001) { if (it % 2 == 1) 0x40 else 0 })
        Wav.repair(file)
        assertEquals(1000, Wav.durationMs(file))
        val samples = Wav.read(file)
        assertEquals(16_000, samples.size)
        assertEquals(0.5f, samples.first(), 0.001f)
    }
}
