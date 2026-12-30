package com.meowvoice.app.record

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 16kHz・モノラル・16bit の WAV。録音と文字起こしで同じ形を使う */
object Wav {
    const val RATE = 16000
    const val HEADER = 44
    private const val BYTES_PER_MS = RATE * 2 / 1000

    fun header(dataSize: Int): ByteArray =
        ByteBuffer.allocate(HEADER).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(dataSize + HEADER - 8)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // モノラル
            putInt(RATE)
            putInt(RATE * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }.array()

    fun durationMs(file: File): Long = maxOf(file.length() - HEADER, 0) / BYTES_PER_MS

    /** 書きかけ（先頭が空のまま）の録音に、長さを入れて直す */
    fun repair(file: File) {
        if (file.length() < HEADER) return
        RandomAccessFile(file, "rw").use {
            val size = ((it.length() - HEADER) / 2 * 2).toInt()
            it.seek(0)
            it.write(header(size))
        }
    }

    fun read(file: File): FloatArray {
        val bytes = file.readBytes()
        val count = maxOf(bytes.size - HEADER, 0) / 2
        val buffer = ByteBuffer.wrap(bytes, minOf(HEADER, bytes.size), count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return FloatArray(count) { buffer.get(it) / 32768f }
    }
}
