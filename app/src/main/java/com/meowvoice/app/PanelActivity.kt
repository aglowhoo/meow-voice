package com.meowvoice.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowvoice.app.record.RecState
import com.meowvoice.app.record.RecordingService
import com.meowvoice.app.ui.Player
import com.meowvoice.app.ui.RecordPanel
import com.meowvoice.app.ui.STARTED_BAR_MS
import com.meowvoice.app.ui.StartedBar
import com.meowvoice.app.ui.VoiceTheme
import com.meowvoice.app.ui.rememberMicAccess
import kotlinx.coroutines.delay

/** ウィジェットや通知から録音するときの、今の画面の下に出す小さいパネル */
class PanelActivity : ComponentActivity() {
    private val app get() = application as MeowApp

    /** 「話す」で開いた回数。増えるたびに録音を始める */
    private var request by mutableIntStateOf(0)
    private var begun by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.action == ACTION_SPEAK) {
            request = 1
        } else {
            begun = app.recording.active
            if (!begun) finish()
        }
        setContent { VoiceTheme { Panel() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_SPEAK) request++
    }

    @Composable
    private fun Panel() {
        val state by app.recording.state.collectAsStateWithLifecycle()
        val started by app.recording.started.collectAsStateWithLifecycle()
        val speak = rememberMicAccess(
            onGranted = {
                Player.stop()
                RecordingService.start(this)
            },
            onDenied = ::finish,
        )

        LaunchedEffect(request) {
            if (request > 0 && !app.recording.active) {
                begun = false
                app.recording.dismissStarted()
                speak()
            }
        }
        if (state != RecState.Idle) begun = true

        // 録音が終わったら閉じる。タイマーを始めたときは、「取り消す」を少し出してから
        LaunchedEffect(state, started, begun) {
            if (!begun || state != RecState.Idle) return@LaunchedEffect
            if (started != null) {
                delay(STARTED_BAR_MS)
                app.recording.dismissStarted()
            }
            finish()
        }

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            if (state != RecState.Idle) {
                RecordPanel(state, onStop = app.recording::stop, onCancel = app.recording::cancel)
            } else {
                started?.let {
                    StartedBar(
                        seconds = it.seconds,
                        onUndo = app.recording::undoStarted,
                        onToMemo = if (it.historyId != null) app.recording::startedToMemo else null,
                        modifier = Modifier.navigationBarsPadding().padding(16.dp),
                    )
                }
            }
        }
    }

    companion object {
        private const val ACTION_SPEAK = "com.meowvoice.app.SPEAK"

        fun speakIntent(context: Context): Intent = Intent(context, PanelActivity::class.java)
            .setAction(ACTION_SPEAK)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
