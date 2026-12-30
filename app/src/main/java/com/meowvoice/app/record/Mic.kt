package com.meowvoice.app.record

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile
import kotlin.concurrent.thread

/**
 * マイクを1回だけ開き、同じ音をファイルに保存して [onChunk] にも渡す。
 * [onChunk] は録音のスレッドで呼ぶ
 */
class Mic(
    private val file: File,
    private val onChunk: (ByteArray) -> Unit,
    private val onError: () -> Unit,
    /** 開発版の確認用：マイクの代わりに、この WAV を実際の速さで読む（終わったら無音） */
    private val testInput: File? = null,
) {
    @Volatile
    private var running = false
    private var worker: Thread? = null

    @SuppressLint("MissingPermission") // 始める前に画面が許可を確かめる
    fun start(): Boolean {
        val minSize = AudioRecord.getMinBufferSize(Wav.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                Wav.RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minSize, Wav.RATE),
            )
        }.getOrNull() ?: return false
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }
        record.startRecording()
        running = true
        val test = testInput?.inputStream()?.apply { skip(Wav.HEADER.toLong()) }
        worker = thread(name = "mic") {
            try {
                RandomAccessFile(file, "rw").use { out ->
                    out.setLength(0)
                    out.write(ByteArray(Wav.HEADER))
                    val buffer = ByteArray(3200) // 0.1 秒
                    var total = 0
                    while (running) {
                        var n = record.read(buffer, 0, buffer.size)
                        if (test != null && n > 0) {
                            // 時間の進み方はマイクに合わせ、中身だけファイルに差し替える
                            val got = maxOf(test.read(buffer, 0, n), 0)
                            buffer.fill(0, got, n)
                        }
                        if (n < 0) {
                            if (running) onError()
                            break
                        }
                        if (n == 0) continue
                        out.write(buffer, 0, n)
                        total += n
                        onChunk(buffer.copyOf(n))
                    }
                    out.seek(0)
                    out.write(Wav.header(total))
                }
            } catch (e: Exception) {
                if (running) onError()
            } finally {
                runCatching { test?.close() }
                runCatching { record.stop() }
                record.release()
            }
        }
        return true
    }

    /** 書き終わるまで待つ。録音のスレッドからは呼ばない */
    fun stop() {
        running = false
        worker?.join()
        worker = null
    }
}
