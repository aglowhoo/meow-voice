package com.meowvoice.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.UiModeManager
import com.meowvoice.app.asr.Transcriber
import com.meowvoice.app.data.Prefs
import com.meowvoice.app.data.Store
import com.meowvoice.app.data.ThemeChoice
import com.meowvoice.app.record.Recording
import com.meowvoice.app.timer.Timers
import com.meowvoice.app.widget.VoiceWidget
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** 通知の種類 */
object Channels {
    const val RING = "ring"
    const val MISSED = "missed"
    const val RECORDING = "recording"
    const val STANDBY = "standby"
}

class MeowApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var store: Store
        private set
    lateinit var transcriber: Transcriber
        private set
    lateinit var timers: Timers
        private set
    lateinit var recording: Recording
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        store = Store(this)
        transcriber = Transcriber(this, store)
        timers = Timers(this, store)
        recording = Recording(this, store, transcriber, timers)

        createChannels()
        applyTheme(prefs.theme)
        recording.recover()
        timers.restore()
        StandbyNotification.update(this)

        MainScope().launch {
            store.timers.collect { VoiceWidget.updateAll(this@MeowApp) }
        }
    }

    /** アプリの明るい・暗いを、起動画面や通知も含めて合わせる */
    fun applyTheme(theme: ThemeChoice) {
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (theme) {
                ThemeChoice.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeChoice.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeChoice.DARK -> UiModeManager.MODE_NIGHT_YES
            },
        )
    }

    private fun createChannels() {
        fun channel(id: String, name: Int, importance: Int) =
            NotificationChannel(id, getString(name), importance).apply { setShowBadge(false) }

        getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                // 鳴らす音と振動はサービスが出す
                channel(Channels.RING, R.string.channel_ring, NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(null, null)
                    enableVibration(false)
                },
                channel(Channels.MISSED, R.string.channel_missed, NotificationManager.IMPORTANCE_DEFAULT),
                channel(Channels.RECORDING, R.string.channel_recording, NotificationManager.IMPORTANCE_LOW),
                channel(Channels.STANDBY, R.string.standby, NotificationManager.IMPORTANCE_LOW),
            ),
        )
    }
}
