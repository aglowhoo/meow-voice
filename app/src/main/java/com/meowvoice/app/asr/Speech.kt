package com.meowvoice.app.asr

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.meowvoice.app.record.Wav
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

private const val TAG = "Speech"

/** 音を渡し終えてから、結果を待つ時間 */
private const val RESULT_TIMEOUT_MS = 8_000L

/** ファイルから渡すときの 0.1 秒分と、その間隔。実際の4倍の速さ（これより速いと、音が欠ける） */
private const val FILE_CHUNK = 3200
private const val FILE_CHUNK_MS = 25L

/**
 * 端末内の音声認識の1回分。アプリが持っている音（16kHz・モノラル・16bit）をパイプで渡す。
 * 声を外に送らないように、端末内の認識だけを使う。[feed] のほかは、メインのスレッドで呼ぶ。
 *
 * [onUpdate] は、途中の文と、いま黙っているかどうか。
 * [onEnd] はメインのスレッドで1回だけ呼ぶ。できなければ null。[finish] の前に呼ばれたら、途中で終わっている
 */
class Speech(
    context: Context,
    private val onUpdate: (text: String, quiet: Boolean) -> Unit = { _, _ -> },
    private val onEnd: (String?) -> Unit,
) : RecognitionListener {
    private val main = Handler(Looper.getMainLooper())
    private val queue = LinkedBlockingQueue<ByteArray>()
    private var recognizer: SpeechRecognizer? = null
    private var source: ParcelFileDescriptor? = null

    private val segments = StringBuilder()
    private var partial = ""
    private var quiet = true

    @Volatile
    private var ended = false
    private val timeout = Runnable { end(null) }

    init {
        try {
            val (read, write) = ParcelFileDescriptor.createPipe().let { it[0] to it[1] }
            source = read
            thread(name = "speech-feed") { pump(write) }
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context).also {
                it.setRecognitionListener(this)
                it.startListening(intent(read))
            }
        } catch (e: Exception) {
            Log.e(TAG, "start failed", e)
            main.post { end(null) }
        }
    }

    /** どのスレッドからでもよい */
    fun feed(pcm: ByteArray) {
        if (!ended && pcm.isNotEmpty()) queue.put(pcm)
    }

    /** 音を渡し終えた。結果は [onEnd] に返る */
    fun finish() {
        if (ended) return
        queue.put(ByteArray(0))
        main.postDelayed(timeout, RESULT_TIMEOUT_MS)
    }

    /** 録音ファイル（[Wav] の形）を全部渡して終わる */
    fun feedFile(file: File) {
        thread(name = "speech-file") {
            val ok = runCatching {
                file.inputStream().use { input ->
                    input.skip(Wav.HEADER.toLong())
                    val buffer = ByteArray(FILE_CHUNK)
                    while (!ended) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        feed(buffer.copyOf(n))
                        Thread.sleep(FILE_CHUNK_MS)
                    }
                }
            }.isSuccess
            main.post { if (ok) finish() else end(null) }
        }
    }

    /** 結果はいらない。[onEnd] は呼ばない */
    fun cancel() {
        if (ended) return
        ended = true
        release()
    }

    private fun pump(write: ParcelFileDescriptor) {
        runCatching {
            ParcelFileDescriptor.AutoCloseOutputStream(write).use { out ->
                while (true) {
                    val chunk = queue.take()
                    if (chunk.isEmpty()) break
                    out.write(chunk)
                }
            }
        }.onFailure { if (!ended) Log.w(TAG, "feed: ${it.message}") }
    }

    private fun release() {
        main.removeCallbacks(timeout)
        queue.clear()
        queue.put(ByteArray(0))
        runCatching { recognizer?.destroy() }
        recognizer = null
        runCatching { source?.close() }
        source = null
    }

    private fun end(text: String?) {
        if (ended) return
        ended = true
        release()
        onEnd(text)
    }

    private fun intent(read: ParcelFileDescriptor) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
        putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, read)
        putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
        putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
        putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, Wav.RATE)
        putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
    }

    private fun first(results: Bundle?) =
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    private fun update() {
        if (!ended) onUpdate(segments.toString() + partial, quiet)
    }

    override fun onPartialResults(partialResults: Bundle?) {
        partial = first(partialResults)
        update()
    }

    override fun onSegmentResults(segmentResults: Bundle) {
        segments.append(first(segmentResults))
        partial = ""
        quiet = true
        update()
    }

    override fun onBeginningOfSpeech() {
        quiet = false
        update()
    }

    override fun onEndOfSpeech() {
        quiet = true
        update()
    }

    override fun onEndOfSegmentedSession() = end(segments.toString())

    override fun onResults(results: Bundle?) {
        segments.append(first(results))
        end(segments.toString())
    }

    override fun onError(error: Int) {
        // 言葉が無かっただけのときは、そこまでの文（無ければ空）を結果にする
        val silent = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
        if (!silent) Log.w(TAG, "error $error")
        end(if (silent) segments.toString() else null)
    }

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}
