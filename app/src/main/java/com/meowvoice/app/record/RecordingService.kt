package com.meowvoice.app.record

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.widget.Toast
import com.meowvoice.app.Channels
import com.meowvoice.app.MeowApp
import com.meowvoice.app.PanelActivity
import com.meowvoice.app.R
import com.meowvoice.app.logic.Formats
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val NOTIFICATION = 30

/** 録音している間だけ動くサービス。画面を消しても録音を続け、通知に「止める」「取り消す」を出す */
class RecordingService : Service() {
    private val scope = MainScope()
    private var watching = false
    private var lastStartId = 0
    private var wakeLock: PowerManager.WakeLock? = null
    private val recording get() = (application as MeowApp).recording

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        when (intent?.action) {
            ACTION_STOP -> recording.stop()
            ACTION_CANCEL -> recording.cancel()
            ACTION_START -> begin()
        }
        if (!watching && !recording.active) stopSelf(startId)
        return START_NOT_STICKY
    }

    private fun begin() {
        runCatching {
            startForeground(NOTIFICATION, notification(0), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        }.onSuccess {
            if (!recording.start()) Toast.makeText(this, R.string.mic_failed, Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, R.string.mic_failed, Toast.LENGTH_SHORT).show()
        }
        if (!recording.active) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(lastStartId)
            return
        }
        if (watching) return
        watching = true
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "meowvoice:record")
            .apply { acquire(6 * 60 * 60 * 1000L) }
        val since = (recording.state.value as? RecState.Recording)?.since ?: SystemClock.elapsedRealtime()
        val manager = getSystemService(NotificationManager::class.java)
        val ticker = scope.launch {
            while (true) {
                delay(1000 - (SystemClock.elapsedRealtime() - since) % 1000)
                if (recording.state.value is RecState.Recording) {
                    manager.notify(NOTIFICATION, notification(SystemClock.elapsedRealtime() - since))
                }
            }
        }
        scope.launch {
            recording.state.first { it == RecState.Idle }
            ticker.cancel()
            watching = false
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(lastStartId)
        }
    }

    private fun notification(elapsed: Long): Notification {
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, PanelActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, Channels.RECORDING)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setColor(getColor(R.color.icon_cat))
            .setContentTitle(getString(R.string.notif_recording, Formats.length(elapsed)))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(action(R.string.stop, ACTION_STOP))
            .addAction(action(R.string.cancel_action, ACTION_CANCEL))
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun action(label: Int, action: String): Notification.Action {
        val intent = PendingIntent.getService(
            this, 0, Intent(this, RecordingService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat_mic), getString(label), intent).build()
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.meowvoice.app.START_RECORDING"
        private const val ACTION_STOP = "com.meowvoice.app.STOP_RECORDING"
        private const val ACTION_CANCEL = "com.meowvoice.app.CANCEL_RECORDING"

        /** 画面が前にあるときに呼ぶ（バックグラウンドからはマイクのサービスを始められない） */
        fun start(context: Context) {
            context.startForegroundService(Intent(context, RecordingService::class.java).setAction(ACTION_START))
        }
    }
}
