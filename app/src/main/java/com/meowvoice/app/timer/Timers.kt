package com.meowvoice.app.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.meowvoice.app.MainActivity
import com.meowvoice.app.R
import com.meowvoice.app.data.Store
import com.meowvoice.app.data.TimerItem
import com.meowvoice.app.logic.Durations

/** 鳴りっぱなしにせず鳴りやむまで。端末が止まっていて、これより遅れた分は「鳴りました」だけを出す */
const val RING_LIMIT_MS = 60_000L

/** タイマーの開始、停止、延長と、目覚ましの予約 */
class Timers(private val context: Context, private val store: Store) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun start(name: String, seconds: Int): TimerItem {
        val timer = store.addTimer(name, seconds, System.currentTimeMillis() + seconds * 1000L)
        schedule(timer.id, timer.endAt)
        return timer
    }

    /** 止める（動いているものも鳴っているものも） */
    @Synchronized
    fun stop(id: Long) {
        alarms.cancel(alarmIntent(id))
        store.deleteTimer(id)
    }

    @Synchronized
    fun addMinute(id: Long) {
        val timer = store.timer(id) ?: return
        val from = if (timer.ringing) System.currentTimeMillis() else timer.endAt
        val endAt = from + 60_000
        store.setTimer(id, endAt, ringing = false)
        schedule(id, endAt)
    }

    /** 時間になった。鳴らし始めるなら true */
    @Synchronized
    fun ring(id: Long): Boolean {
        val timer = store.timer(id) ?: return false
        if (timer.ringing) return false
        store.setTimer(id, timer.endAt, ringing = true)
        return true
    }

    /** 起動したとき、再起動やアプリの更新のあとに、予約を入れ直す */
    @Synchronized
    fun restore() {
        val now = System.currentTimeMillis()
        for (timer in store.timers.value) {
            // アプリが起動した時点で「鳴っている」ものは、鳴らすサービスが途中で終わっている
            if (timer.ringing || now - timer.endAt >= RING_LIMIT_MS) missed(timer) else schedule(timer.id, timer.endAt)
        }
    }

    /** 誰も止めずに鳴りやんだ（または鳴らせなかった）。通知に残して消す */
    @Synchronized
    fun missed(timer: TimerItem) {
        TimerNotifications.missed(context, timer)
        stop(timer.id)
    }

    private fun schedule(id: Long, endAt: Long) {
        val show = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_SHOW_TIMERS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(endAt, show), alarmIntent(id))
    }

    private fun alarmIntent(id: Long): PendingIntent = TimerReceiver.intent(context, TimerReceiver.ACTION_RING, id)

    companion object {
        /** 通知などで使う呼び名：名前があれば名前、なければ「8分」 */
        fun shortName(timer: TimerItem): String = timer.name.ifEmpty { Durations.label(timer.seconds) }

        /** 画面で使う呼び名：名前があれば名前、なければ「8分のタイマー」 */
        fun title(context: Context, timer: TimerItem): String =
            timer.name.ifEmpty { context.getString(R.string.timer_label, Durations.label(timer.seconds)) }
    }
}

internal fun timerUri(id: Long): Uri = Uri.parse("meowvoice://timer/$id")
