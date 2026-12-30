package com.meowvoice.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 本文の文字起こしの状態。DB に入る値なので順番を変えない */
enum class TextState { PENDING, DONE, FAILED }

data class Memo(
    val id: Long,
    val created: Long,
    val durationMs: Long,
    val text: String,
    val audio: String,
    val state: TextState,
    /** 「○分のタイマーにする」を出すときの秒数 */
    val suggest: Int?,
)

data class TimerItem(
    val id: Long,
    val name: String,
    /** ラベルに出す長さ（「8分のタイマー」） */
    val seconds: Int,
    val endAt: Long,
    val ringing: Boolean,
)

/** タイマーを指示した録音。1日だけ残す */
data class VoiceLog(
    val id: Long,
    val created: Long,
    val durationMs: Long,
    val text: String,
    val audio: String,
)

/** メモ、タイマー、声の指示の履歴。読み書きはどのスレッドからでもよい */
class Store(context: Context) {
    private val db = Db(context.applicationContext)

    /** 録音の置き場所 */
    val audioDir = File(context.filesDir, "audio").apply { mkdirs() }

    private val _memos = MutableStateFlow<List<Memo>>(emptyList())
    val memos: StateFlow<List<Memo>> = _memos
    private val _timers = MutableStateFlow<List<TimerItem>>(emptyList())
    val timers: StateFlow<List<TimerItem>> = _timers
    private val _history = MutableStateFlow<List<VoiceLog>>(emptyList())
    val history: StateFlow<List<VoiceLog>> = _history

    init {
        reloadMemos()
        reloadTimers()
        purgeHistory(System.currentTimeMillis())
    }

    fun audio(name: String) = File(audioDir, name)

    // ---- メモ ----

    @Synchronized
    fun addMemo(created: Long, durationMs: Long, audio: String, text: String = "", state: TextState = TextState.PENDING, suggest: Int? = null): Long {
        val id = db.writableDatabase.insertOrThrow(
            MEMO, null,
            ContentValues().apply {
                put("created", created)
                put("duration_ms", durationMs)
                put("audio", audio)
                put("text", text)
                put("state", state.ordinal)
                put("suggest", suggest)
            },
        )
        reloadMemos()
        return id
    }

    fun memo(id: Long): Memo? = _memos.value.firstOrNull { it.id == id }

    @Synchronized
    fun setTranscript(id: Long, text: String, state: TextState, suggest: Int?) {
        updateMemo(id, ContentValues().apply {
            put("text", text)
            put("state", state.ordinal)
            put("suggest", suggest)
        })
    }

    @Synchronized
    fun setMemoText(id: Long, text: String, suggest: Int?) {
        updateMemo(id, ContentValues().apply {
            put("text", text)
            put("suggest", suggest)
            put("state", TextState.DONE.ordinal)
        })
    }

    @Synchronized
    fun setMemoAudio(id: Long, audio: String) = updateMemo(id, ContentValues().apply { put("audio", audio) })

    private fun updateMemo(id: Long, values: ContentValues) {
        db.writableDatabase.update(MEMO, values, "id = ?", arrayOf(id.toString()))
        reloadMemos()
    }

    @Synchronized
    fun deleteMemo(id: Long) {
        val memo = memo(id) ?: return
        db.writableDatabase.delete(MEMO, "id = ?", arrayOf(id.toString()))
        audio(memo.audio).delete()
        reloadMemos()
    }

    @Synchronized
    private fun reloadMemos() {
        _memos.value = query("SELECT id, created, duration_ms, text, audio, state, suggest FROM $MEMO ORDER BY created DESC, id DESC") {
            Memo(
                it.getLong(0), it.getLong(1), it.getLong(2), it.getString(3), it.getString(4),
                TextState.entries[it.getInt(5)], if (it.isNull(6)) null else it.getInt(6),
            )
        }
    }

    // ---- タイマー ----

    @Synchronized
    fun addTimer(name: String, seconds: Int, endAt: Long): TimerItem {
        val id = db.writableDatabase.insertOrThrow(
            TIMER, null,
            ContentValues().apply {
                put("name", name)
                put("seconds", seconds)
                put("end_at", endAt)
                put("ringing", 0)
            },
        )
        reloadTimers()
        return TimerItem(id, name, seconds, endAt, false)
    }

    fun timer(id: Long): TimerItem? = _timers.value.firstOrNull { it.id == id }

    @Synchronized
    fun setTimer(id: Long, endAt: Long, ringing: Boolean) {
        db.writableDatabase.update(
            TIMER,
            ContentValues().apply {
                put("end_at", endAt)
                put("ringing", if (ringing) 1 else 0)
            },
            "id = ?", arrayOf(id.toString()),
        )
        reloadTimers()
    }

    @Synchronized
    fun deleteTimer(id: Long) {
        db.writableDatabase.delete(TIMER, "id = ?", arrayOf(id.toString()))
        reloadTimers()
    }

    @Synchronized
    private fun reloadTimers() {
        _timers.value = query("SELECT id, name, seconds, end_at, ringing FROM $TIMER ORDER BY end_at, id") {
            TimerItem(it.getLong(0), it.getString(1), it.getInt(2), it.getLong(3), it.getInt(4) != 0)
        }
    }

    // ---- 声の指示の履歴 ----

    @Synchronized
    fun addHistory(created: Long, durationMs: Long, text: String, audio: String): Long {
        val id = db.writableDatabase.insertOrThrow(
            HISTORY, null,
            ContentValues().apply {
                put("created", created)
                put("duration_ms", durationMs)
                put("text", text)
                put("audio", audio)
            },
        )
        reloadHistory()
        return id
    }

    /** 履歴から外す。録音は残す（メモに移すときに使う） */
    @Synchronized
    fun takeHistory(id: Long): VoiceLog? {
        val log = _history.value.firstOrNull { it.id == id } ?: return null
        db.writableDatabase.delete(HISTORY, "id = ?", arrayOf(id.toString()))
        reloadHistory()
        return log
    }

    /** 1日より古い履歴を、録音ごと消す */
    @Synchronized
    fun purgeHistory(now: Long) {
        reloadHistory()
        val old = _history.value.filter { now - it.created >= HISTORY_KEEP_MS }
        if (old.isEmpty()) return
        for (log in old) {
            db.writableDatabase.delete(HISTORY, "id = ?", arrayOf(log.id.toString()))
            audio(log.audio).delete()
        }
        reloadHistory()
    }

    @Synchronized
    private fun reloadHistory() {
        _history.value = query("SELECT id, created, duration_ms, text, audio FROM $HISTORY ORDER BY created DESC, id DESC") {
            VoiceLog(it.getLong(0), it.getLong(1), it.getLong(2), it.getString(3), it.getString(4))
        }
    }

    private fun <T> query(sql: String, row: (Cursor) -> T): List<T> =
        db.readableDatabase.rawQuery(sql, null).use { c ->
            buildList { while (c.moveToNext()) add(row(c)) }
        }

    private class Db(context: Context) : SQLiteOpenHelper(context, "voice.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE $MEMO (id INTEGER PRIMARY KEY AUTOINCREMENT, created INTEGER NOT NULL, " +
                    "duration_ms INTEGER NOT NULL, text TEXT NOT NULL, audio TEXT NOT NULL, state INTEGER NOT NULL, suggest INTEGER)",
            )
            db.execSQL(
                "CREATE TABLE $TIMER (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, " +
                    "seconds INTEGER NOT NULL, end_at INTEGER NOT NULL, ringing INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE $HISTORY (id INTEGER PRIMARY KEY AUTOINCREMENT, created INTEGER NOT NULL, " +
                    "duration_ms INTEGER NOT NULL, text TEXT NOT NULL, audio TEXT NOT NULL)",
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    }

    companion object {
        private const val MEMO = "memo"
        private const val TIMER = "timer"
        private const val HISTORY = "history"
        const val HISTORY_KEEP_MS = 24 * 60 * 60 * 1000L
    }
}
