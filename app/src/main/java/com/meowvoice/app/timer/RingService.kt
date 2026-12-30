package com.meowvoice.app.timer

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import com.meowvoice.app.MeowApp
import com.meowvoice.app.data.TimerItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val NOTIFICATION = 20

/** 時間になったら、止めるまで鳴らす。誰も止めないときは1分で鳴りやむ */
class RingService : Service() {
    private val scope = MainScope()
    private val timeouts = mutableMapOf<Long, Job>()
    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var watching = false
    private var lastStartId = 0
    private val app get() = application as MeowApp

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val ringing = app.store.timers.value.filter { it.ringing }
        // startForegroundService のあとは、すぐに通知を出さないといけない
        val first = ringing.firstOrNull() ?: TimerItem(0, "", 0, System.currentTimeMillis(), true)
        startForeground(NOTIFICATION, TimerNotifications.ringing(this, first), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        if (ringing.isEmpty()) {
            stopSelf(startId)
        } else if (!watching) {
            watching = true
            startSound()
            scope.launch { app.store.timers.collect { update(it.filter { timer -> timer.ringing }) } }
        }
        return START_NOT_STICKY
    }

    /** 鳴っているタイマーが変わったら、通知と時間切れを合わせる */
    private fun update(ringing: List<TimerItem>) {
        val ids = ringing.map { it.id }.toSet()
        timeouts.keys.filter { it !in ids }.toList().forEach { timeouts.remove(it)?.cancel() }
        for (timer in ringing) {
            timeouts.getOrPut(timer.id) {
                scope.launch {
                    delay(RING_LIMIT_MS)
                    app.store.timer(timer.id)?.takeIf { it.ringing }?.let { app.timers.missed(it) }
                }
            }
        }
        val first = ringing.firstOrNull()
        if (first == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            // 直後に次が鳴り始めたときは、止めない
            stopSelf(lastStartId)
        } else {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION, TimerNotifications.ringing(this, first))
        }
    }

    private fun startSound() {
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "meowvoice:ring")
            .apply { acquire(10 * RING_LIMIT_MS) }

        val alarm = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val sound = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_NOTIFICATION)
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(alarm)
                setDataSource(this@RingService, sound!!)
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull()

        getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, 600, 600), 0),
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
        )
    }

    override fun onDestroy() {
        scope.cancel()
        player?.release()
        player = null
        getSystemService(VibratorManager::class.java).defaultVibrator.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}
