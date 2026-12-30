package com.meowvoice.app.asr

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.SpeechRecognizer
import com.meowvoice.app.data.Store
import com.meowvoice.app.data.TextState
import com.meowvoice.app.logic.Judge
import com.meowvoice.app.logic.Spaces
import com.meowvoice.app.record.M4a
import java.io.File
import kotlin.concurrent.thread

/**
 * 録音ファイルを後から文字にする。認識は同時に1つだけで、録音中はメモの分を始めない。
 * [queueMemo] のほかは、メインのスレッドで呼ぶ
 */
class Transcriber(private val context: Context, private val store: Store) {
    private val main = Handler(Looper.getMainLooper())
    private val queue = LinkedHashSet<Long>()
    private val compressing = HashSet<Long>()
    private var current: Pair<Long, Speech>? = null
    private var recording = false

    /** 端末内の認識が使える端末かどうか */
    val ready: Boolean get() = SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    /** 途中のメモがあれば、いったんやめて、録音のあとでやり直す */
    fun recordingStarted() {
        recording = true
        current?.let { (id, speech) ->
            speech.cancel()
            queue.add(id)
            current = null
        }
    }

    fun recordingEnded() {
        recording = false
        next()
    }

    /** 録音ファイルを文字にする。[done] はメインのスレッドで呼ぶ。できなければ null */
    fun transcribe(wav: File, done: (String?) -> Unit): Speech = Speech(context, onEnd = done).also { it.feedFile(wav) }

    /** メモの本文を後で文字にする。どのスレッドからでもよい */
    fun queueMemo(id: Long) {
        main.post {
            if (current?.first != id) queue.add(id)
            next()
        }
    }

    /** まだ文字になっていないメモと、まだ縮めていない録音を、順番に入れる。画面が前にあるときに呼ぶ */
    fun queuePending() {
        for (memo in store.memos.value.asReversed()) {
            if (memo.state != TextState.DONE || memo.audio.endsWith(".wav")) queueMemo(memo.id)
        }
    }

    private fun next() {
        while (!recording && current == null) {
            val id = queue.firstOrNull() ?: return
            queue.remove(id)
            val memo = store.memo(id) ?: continue
            val wav = store.audio(memo.audio)
            if (memo.state == TextState.DONE) {
                compress(id, wav)
                continue
            }
            if (!ready || !memo.audio.endsWith(".wav") || !wav.exists()) continue
            current = id to transcribe(wav) { text ->
                current = null
                save(id, wav, text)
                next()
            }
        }
    }

    private fun save(id: Long, wav: File, text: String?) {
        // 文字にしている間に手で直されていたら、そちらを残す
        if (store.memo(id)?.state != TextState.DONE) {
            if (text == null) {
                store.setTranscript(id, "", TextState.FAILED, null)
                return
            }
            val cleaned = Spaces.clean(text)
            store.setTranscript(id, cleaned, TextState.DONE, Judge.suggestion(cleaned))
        }
        compress(id, wav)
    }

    private fun compress(id: Long, wav: File) {
        if (!wav.name.endsWith(".wav") || !wav.exists() || !compressing.add(id)) return
        thread(name = "m4a") {
            val out = File(wav.parentFile, wav.nameWithoutExtension + ".m4a")
            if (M4a.encode(wav, out)) {
                if (store.memo(id) == null) {
                    out.delete()
                } else {
                    store.setMemoAudio(id, out.name)
                    wav.delete()
                }
            }
            main.post { compressing.remove(id) }
        }
    }
}
