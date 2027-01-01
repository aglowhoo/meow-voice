package com.meowvoice.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.meowvoice.app.data.Export
import com.meowvoice.app.record.RecordingService
import com.meowvoice.app.ui.AddTimerDialog
import com.meowvoice.app.ui.EditScreen
import com.meowvoice.app.ui.LicensesScreen
import com.meowvoice.app.ui.MainScreen
import com.meowvoice.app.ui.Player
import com.meowvoice.app.ui.SettingsScreen
import com.meowvoice.app.ui.Tab
import com.meowvoice.app.ui.VoiceTheme
import com.meowvoice.app.ui.rememberMicAccess
import com.meowvoice.app.ui.rememberNotificationAccess
import kotlin.concurrent.thread

/** 起動画面の「耳ぴょこ」が終わるまでの時間 */
private const val SPLASH_ANIMATION_MS = 1100L

private enum class Screen { HOME, EDIT, SETTINGS, LICENSES }

class MainActivity : ComponentActivity() {
    private val app get() = application as MeowApp
    private var tab by mutableStateOf(Tab.MEMO)
    private var goHome by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        savedInstanceState?.getString("tab")?.let { tab = Tab.valueOf(it) }
        if (savedInstanceState == null) {
            handle(intent)
            holdSplashUntilAnimationEnds()
        }
        splashScreen.setOnExitAnimationListener { splash ->
            splash.animate().alpha(0f).setDuration(220).withEndAction { splash.remove() }.start()
        }
        setContent {
            VoiceTheme {
                // 全体を1枚の層にする。層がないと、重ねた画面（設定や録音パネル）を
                // 取り除いただけでは描き直されず、閉じた画面の絵が残る
                Box(Modifier.fillMaxSize().graphicsLayer()) { Root() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("tab", tab.name)
    }

    override fun onResume() {
        super.onResume()
        app.store.purgeHistory(System.currentTimeMillis())
        StandbyNotification.update(this)
        app.transcriber.queuePending()
    }

    override fun onStop() {
        super.onStop()
        Player.stop()
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == ACTION_SHOW_TIMERS) {
            tab = Tab.TIMER
            goHome = true
        }
    }

    @Composable
    private fun Root() {
        var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
        var editId by rememberSaveable { mutableLongStateOf(0L) }
        var query by rememberSaveable { mutableStateOf<String?>(null) }
        var adding by rememberSaveable { mutableStateOf(false) }
        if (goHome) {
            screen = Screen.HOME
            goHome = false
        }

        val withNotifications = rememberNotificationAccess()
        val speak = rememberMicAccess(onGranted = {
            Player.stop()
            RecordingService.start(this)
        })
        val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) exportTo(uri)
        }

        MainScreen(
            tab = tab,
            onTab = { tab = it },
            query = query,
            onQuery = { query = it },
            onSpeak = speak,
            onOpenMemo = { editId = it; screen = Screen.EDIT },
            onSettings = { screen = Screen.SETTINGS },
            onAddTimer = { adding = true },
        )
        // ほかの画面は、一覧の上に重ねて出す（戻ったときに一覧の位置が残る）。下の一覧にはタップを通さない
        if (screen != Screen.HOME) Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
            when (screen) {
                Screen.HOME -> {}
                Screen.EDIT -> EditScreen(editId) { screen = Screen.HOME }
                Screen.SETTINGS -> SettingsScreen(
                    onClose = { screen = Screen.HOME },
                    onExport = { export.launch(Export.fileName(System.currentTimeMillis())) },
                    onLicenses = { screen = Screen.LICENSES },
                    withNotifications = withNotifications,
                )
                Screen.LICENSES -> LicensesScreen { screen = Screen.SETTINGS }
            }
        }

        if (adding) {
            AddTimerDialog(
                onDismiss = { adding = false },
                onStart = { name, seconds ->
                    adding = false
                    withNotifications { app.timers.start(name, seconds) }
                },
            )
        }
    }

    private fun exportTo(uri: Uri) {
        val memos = app.store.memos.value
        thread(name = "export") {
            val ok = runCatching {
                Export.write(contentResolver.openOutputStream(uri, "wt")!!, memos, app.store::audio)
            }.isSuccess
            runOnUiThread {
                Toast.makeText(this, if (ok) R.string.export_done else R.string.export_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** 最初の描画を待たせることで、起動画面のアニメを最後まで見せる（コールドスタートのときだけ効く） */
    private fun holdSplashUntilAnimationEnds() {
        val readyAt = Process.getStartUptimeMillis() + SPLASH_ANIMATION_MS
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (SystemClock.uptimeMillis() < readyAt) {
                    content.postInvalidateDelayed(16)
                    return false
                }
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    companion object {
        const val ACTION_SHOW_TIMERS = "com.meowvoice.app.SHOW_TIMERS"
    }
}
