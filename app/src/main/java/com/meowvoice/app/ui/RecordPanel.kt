package com.meowvoice.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meowvoice.app.R
import com.meowvoice.app.logic.Formats
import com.meowvoice.app.record.RecState

/** 画面の下に出す録音のパネル（見本の③） */
@Composable
fun RecordPanel(state: RecState, onStop: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalColors.current
    val recording = state as? RecState.Recording
    val elapsed = recording?.let { android.os.SystemClock.elapsedRealtime() - it.since }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(c.card)
            // パネルの上のタップが後ろに通らないようにする
            .pointerInput(Unit) {}
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(12.dp).background(c.recordDot, CircleShape))
            Text(
                stringResource(if (state is RecState.Finishing) R.string.transcribing else R.string.recording),
                color = c.text,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f),
            )
            if (elapsed != null) Text(Formats.length(elapsed), color = c.text, fontSize = 18.sp, style = tabular)
        }

        val levels = recording?.levels
        Canvas(Modifier.size(width = 300.dp, height = 48.dp)) {
            if (levels == null) return@Canvas
            val step = size.width / levels.size
            levels.forEachIndexed { i, level ->
                // 話し声の大きさ（RMS 0.01〜0.2 くらい）が見えるように広げる
                val half = 2.dp.toPx() + (kotlin.math.sqrt(level) * 2.2f).coerceAtMost(1f) * (size.height / 2 - 5.dp.toPx())
                val x = step * i + step / 2
                drawLine(c.accent, Offset(x, size.height / 2 - half), Offset(x, size.height / 2 + half), 5.dp.toPx(), StrokeCap.Round)
            }
        }

        Box(
            Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(if (recording != null) c.accent else c.accentSoft)
                .clickable(enabled = recording != null, role = Role.Button, onClick = onStop),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.stop, stringResource(R.string.stop), tint = c.onAccent, modifier = Modifier.size(28.dp))
        }
        Text(
            stringResource(R.string.recording_hint),
            color = c.textSub,
            fontSize = 13.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
        )
        PillButton(stringResource(R.string.cancel_action), onCancel, color = c.textSub)
    }
}
