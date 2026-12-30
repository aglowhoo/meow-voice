package com.meowvoice.app.timer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowvoice.app.MeowApp
import com.meowvoice.app.R
import com.meowvoice.app.logic.Durations
import com.meowvoice.app.ui.Icons
import com.meowvoice.app.ui.LocalColors
import com.meowvoice.app.ui.PillButton
import com.meowvoice.app.ui.VoiceTheme

/** 鳴っている画面（見本の⑤）。ロック中でも前に出る */
class RingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        val app = application as MeowApp
        setContent {
            VoiceTheme {
                val c = LocalColors.current
                val timers by app.store.timers.collectAsStateWithLifecycle()
                val timer = timers.firstOrNull { it.ringing }
                if (timer == null) {
                    LaunchedEffect(Unit) { finish() }
                    return@VoiceTheme
                }
                Column(
                    Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding()
                        .padding(start = 32.dp, end = 32.dp, top = 72.dp, bottom = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.alarm, contentDescription = null, tint = c.accent, modifier = Modifier.size(72.dp))
                    if (timer.name.isNotEmpty()) {
                        Text(
                            timer.name,
                            color = c.text,
                            fontSize = 24.sp,
                            modifier = Modifier.padding(top = 32.dp),
                        )
                    }
                    Text(
                        stringResource(R.string.ringing_title),
                        color = c.text,
                        fontSize = 32.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = if (timer.name.isEmpty()) 32.dp else 8.dp),
                    )
                    Text(
                        stringResource(R.string.timer_label, Durations.label(timer.seconds)),
                        color = c.textSub,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.size(176.dp).clip(CircleShape).background(c.accent)
                            .clickable(role = Role.Button) { app.timers.stop(timer.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.stop), color = c.onAccent, fontSize = 28.sp)
                    }
                    PillButton(
                        stringResource(R.string.plus_minute),
                        { app.timers.addMinute(timer.id) },
                        border = c.accent,
                        height = 52.dp,
                        horizontal = 32.dp,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 28.dp),
                    )
                }
            }
        }
    }
}
