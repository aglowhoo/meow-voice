package com.meowvoice.app.record

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.meowvoice.app.BuildConfig
import com.meowvoice.app.asr.Speech
import com.meowvoice.app.asr.Transcriber
import com.meowvoice.app.data.Store
import com.meowvoice.app.data.TextState
import com.meowvoice.app.data.VoiceLog
import com.meowvoice.app.logic.Judge
import com.meowvoice.app.logic.Judgement
import com.meowvoice.app.logic.Spaces
import com.meowvoice.app.timer.Timers
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 波形に出す本数 */
const val LEVEL_COUNT = 25

/** これより長い録音は、タイマーの指示かどうかを調べない */
private const val JUDGE_LIMIT_SECONDS = 30

/** タイマーの指示を話し終えて、黙りがこれだけ続いたら止める */
private const val QUIET_BEFORE_STOP_MS = 700L

sealed interface RecState {
    data object Idle : RecState

    /** [since] は SystemClock.elapsedRealtime() */
    data class Recording(val since: Long, val levels: List<Float>) : RecState

    /** 止めたあと、タイマーの指示かどうかを調べている間 */
    data object Finishing : RecState
}

/** 声でタイマーを始めたあと、「取り消す」「メモにする」を出すためのもの */
data class Started(val timerId: Long, val seconds: Int, val historyId: Long?)

/** 録音1回の流れ。状態を変えるのはメインのスレッドだけ */
class Recording(
    private val context: Context,
    private val store: Store,
    private val transcriber: Transcriber,
    private val timers: Timers,
) {
    private val main = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<RecState>(RecState.Idle)
    val state: StateFlow<RecState> = _state

    private val _started = MutableStateFlow<Started?>(null)
    val started: StateFlow<Started?> = _started

    private class Session(val created: Long, val file: File, val since: Long) {
        var mic: Mic? = null
        /** 録りながら流している認識。途中で終わったら null */
        var speech: Speech? = null
        /** 録音を止めて、認識の結果を待っている */
        var finishing = false
        var autoStop: Runnable? = null
        @Volatile var samples = 0L
        val levels = ArrayDeque<Float>()

        /** タイマーの指示かどうかを調べる長さ */
        val short: Boolean get() = samples in 1..JUDGE_LIMIT_SECONDS * Wav.RATE.toLong()
    }

    private var session: Session? = null

    val active: Boolean get() = _state.value != RecState.Idle

    /** マイクの許可を確かめてから呼ぶ。開けなければ false */
    fun start(): Boolean {
        if (active) return true
        val created = System.currentTimeMillis()
        val s = Session(created, store.audio("rec-$created.part"), SystemClock.elapsedRealtime())
        transcriber.recordingStarted()
        // 始めの音を落とさないように、マイクより先に用意する
        if (transcriber.ready) {
            s.speech = Speech(context, onUpdate = { text, quiet -> watch(s, text, quiet) }, onEnd = { speechEnded(s, it) })
        }
        val testInput = if (BuildConfig.DEBUG) context.getExternalFilesDir(null)?.resolve("test-input.wav")?.takeIf { it.exists() } else null
        val mic = Mic(s.file, onChunk = { onChunk(s, it) }, onError = { main.post { if (session === s) stop() } }, testInput = testInput)
        s.mic = mic
        if (!mic.start()) {
            s.speech?.cancel()
            s.file.delete()
            transcriber.recordingEnded()
            return false
        }
        session = s
        _started.value = null
        _state.value = RecState.Recording(s.since, List(LEVEL_COUNT) { 0f })
        return true
    }

    /** 録音のスレッド。[pcm] は 16bit の音 */
    private fun onChunk(s: Session, pcm: ByteArray) {
        val shorts = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val count = shorts.limit()
        var sum = 0f
        for (i in 0 until count) {
            val x = shorts.get(i) / 32768f
            sum += x * x
        }
        s.samples += count
        s.speech?.feed(pcm)

        s.levels.addLast(sqrt(sum / maxOf(count, 1)))
        while (s.levels.size > LEVEL_COUNT) s.levels.removeFirst()
        val levels = List(LEVEL_COUNT - s.levels.size) { 0f } + s.levels
        main.post {
            if (session === s && _state.value is RecState.Recording) _state.value = RecState.Recording(s.since, levels)
        }
    }

    /** 途中の文がタイマーの指示で、黙っていたら、自動で止める */
    private fun watch(s: Session, text: String, quiet: Boolean) {
        if (session !== s || _state.value !is RecState.Recording) return
        if (!quiet || !s.short || Judge.judge(text) !is Judgement.Timer) {
            stopWatching(s)
        } else if (s.autoStop == null) {
            val stop = Runnable { if (session === s) stop() }
            s.autoStop = stop
            main.postDelayed(stop, QUIET_BEFORE_STOP_MS)
        }
    }

    private fun stopWatching(s: Session) {
        s.autoStop?.let { main.removeCallbacks(it) }
        s.autoStop = null
    }

    /** 止めるボタン */
    fun stop() {
        val s = session ?: return
        if (_state.value !is RecState.Recording) return
        stopWatching(s)
        _state.value = RecState.Finishing
        background {
            s.mic?.stop()
            main.post {
                if (session !== s) return@post
                s.finishing = true
                s.speech?.finish() ?: fromFile(s)
            }
        }
    }

    private fun speechEnded(s: Session, text: String?) {
        if (session !== s) return
        s.speech = null
        // 録音中に終わったときは、止めたあとでファイルから文字にする
        if (!s.finishing) return
        if (text == null) fromFile(s) else resolve(s, text)
    }

    /** 録りながらの認識ができなかったとき。長い録音は、メモにして後で文字にする */
    private fun fromFile(s: Session) {
        if (s.short && transcriber.ready) {
            s.speech = transcriber.transcribe(s.file) { resolve(s, it) }
        } else {
            resolve(s, null)
        }
    }

    private fun resolve(s: Session, text: String?) {
        if (session !== s) return
        s.speech = null
        val timer = if (s.short && text != null) Judge.judge(text) as? Judgement.Timer else null
        if (timer != null) finishTimer(s, timer) else finishMemo(s, text)
    }

    fun cancel() {
        val s = session ?: return
        session = null
        stopWatching(s)
        s.speech?.cancel()
        _state.value = RecState.Idle
        transcriber.recordingEnded()
        background {
            s.mic?.stop()
            s.file.delete()
        }
    }

    private fun finishMemo(s: Session, text: String?) {
        val file = store.audio("memo-${s.created}.wav")
        s.file.renameTo(file)
        val body = text?.let { Spaces.clean(it) }
        val id = store.addMemo(
            s.created, Wav.durationMs(file), file.name,
            text = body.orEmpty(),
            state = if (body != null) TextState.DONE else TextState.PENDING,
            suggest = body?.let { Judge.suggestion(it) },
        )
        transcriber.queueMemo(id)
        end(s)
    }

    private fun finishTimer(s: Session, judgement: Judgement.Timer) {
        val file = store.audio("voice-${s.created}.wav")
        s.file.renameTo(file)
        val history = store.addHistory(s.created, Wav.durationMs(file), judgement.command, file.name)
        val timer = timers.start(judgement.name, judgement.seconds)
        _started.value = Started(timer.id, timer.seconds, history)
        end(s)
    }

    private fun end(s: Session) {
        session = null
        _state.value = RecState.Idle
        transcriber.recordingEnded()
    }

    private fun background(block: () -> Unit) {
        thread(name = "rec-stop", block = block)
    }

    // ---- 始めたタイマーへの操作 ----

    /** メモの「○分のタイマーにする」 */
    fun startFromMemo(seconds: Int) {
        val timer = timers.start("", seconds)
        _started.value = Started(timer.id, timer.seconds, null)
    }

    fun dismissStarted() {
        _started.value = null
    }

    fun undoStarted() {
        val started = _started.value ?: return
        timers.stop(started.timerId)
        _started.value = null
    }

    /** 指示ではなくメモだった：タイマーをやめて、録音をメモに移す */
    fun startedToMemo() {
        val started = _started.value ?: return
        val log = started.historyId?.let { store.takeHistory(it) } ?: return
        timers.stop(started.timerId)
        _started.value = null
        moveToMemo(log)
    }

    private fun moveToMemo(log: VoiceLog) {
        val from = store.audio(log.audio)
        val to = store.audio("memo-${log.created}.wav")
        if (!from.renameTo(to)) return
        transcriber.queueMemo(store.addMemo(log.created, log.durationMs, to.name))
    }

    /** 録音の途中でアプリが終わったものを、メモに戻す。起動時に、録音を始める前に呼ぶ */
    fun recover() {
        val parts = store.audioDir.listFiles { f -> f.name.startsWith("rec-") && f.name.endsWith(".part") } ?: return
        for (part in parts) {
            val created = part.name.removePrefix("rec-").removeSuffix(".part").toLongOrNull()
            Wav.repair(part)
            if (created == null || Wav.durationMs(part) == 0L) {
                part.delete()
                continue
            }
            val file = store.audio("memo-$created.wav")
            if (part.renameTo(file)) store.addMemo(created, Wav.durationMs(file), file.name, state = TextState.PENDING)
        }
    }
}
