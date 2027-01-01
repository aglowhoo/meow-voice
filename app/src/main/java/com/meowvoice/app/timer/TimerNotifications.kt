package com.meowvoice.app.timer

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import com.meowvoice.app.Channels
import com.meowvoice.app.MainActivity
import com.meowvoice.app.R
import com.meowvoice.app.data.TimerItem

object TimerNotifications {
    /** 鳴っている間の通知（鳴らす音は [RingService] が出す） */
    fun ringing(context: Context, timer: TimerItem): Notification {
        val full = PendingIntent.getActivity(
            context, 0,
            Intent(context, RingingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(context, Channels.RING)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setColor(context.getColor(R.color.icon_cat))
            .setContentTitle(context.getString(R.string.notif_ringing, Timers.title(context, timer)))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
            .addAction(action(context, R.string.stop, TimerReceiver.ACTION_STOP, timer.id))
            .addAction(action(context, R.string.plus_minute, TimerReceiver.ACTION_ADD_MINUTE, timer.id))
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** 1分で鳴りやんだあとに残す */
    fun missed(context: Context, timer: TimerItem) {
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_SHOW_TIMERS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, Channels.MISSED)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setColor(context.getColor(R.color.icon_cat))
            .setContentTitle(context.getString(R.string.notif_missed, Timers.shortName(timer)))
            .setWhen(timer.endAt)
            .setShowWhen(true)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify("missed", timer.id.toInt(), notification)
    }

    private fun action(context: Context, label: Int, action: String, id: Long): Notification.Action =
        Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_stat_mic),
            context.getString(label),
            TimerReceiver.intent(context, action, id),
        ).build()
}
