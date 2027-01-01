package com.meowvoice.app

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon

/** 通知欄に置いておく「タップして話す」。オンの間は、消されても音なしで出し直す */
object StandbyNotification {
    private const val NOTIFICATION = 10

    fun update(context: Context) {
        val app = context.applicationContext as MeowApp
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!app.prefs.standby) {
            manager.cancel(NOTIFICATION)
            return
        }
        val speak = PendingIntent.getActivity(
            context, 2, PanelActivity.speakIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val dismissed = PendingIntent.getBroadcast(
            context, 0, Intent(context, StandbyReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, Channels.STANDBY)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setColor(context.getColor(R.color.icon_cat))
            .setContentTitle(context.getString(R.string.tap_to_speak))
            .setContentIntent(speak)
            .setDeleteIntent(dismissed)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_stat_mic), context.getString(R.string.speak), speak,
                ).build(),
            )
            .build()
        manager.notify(NOTIFICATION, notification)
    }
}

class StandbyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = StandbyNotification.update(context)
}

/** 再起動とアプリの更新のあと。起動時の処理（予約と常駐通知の入れ直し）は [MeowApp] がする */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {}
}
