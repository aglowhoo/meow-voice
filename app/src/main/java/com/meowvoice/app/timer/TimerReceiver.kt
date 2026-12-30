package com.meowvoice.app.timer

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.meowvoice.app.MeowApp

/** 目覚ましの予約と、通知の「止める」「＋1分」を受ける */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MeowApp
        val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return
        when (intent.action) {
            ACTION_RING -> if (app.timers.ring(id)) {
                context.startForegroundService(Intent(context, RingService::class.java))
            }
            ACTION_STOP -> app.timers.stop(id)
            ACTION_ADD_MINUTE -> app.timers.addMinute(id)
        }
    }

    companion object {
        const val ACTION_RING = "com.meowvoice.app.RING"
        const val ACTION_STOP = "com.meowvoice.app.STOP_TIMER"
        const val ACTION_ADD_MINUTE = "com.meowvoice.app.ADD_MINUTE"

        fun intent(context: Context, action: String, id: Long): PendingIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, TimerReceiver::class.java).setAction(action).setData(timerUri(id)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
