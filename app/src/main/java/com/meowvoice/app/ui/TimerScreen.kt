package com.meowvoice.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meowvoice.app.R
import com.meowvoice.app.data.TimerItem
import com.meowvoice.app.data.VoiceLog
import com.meowvoice.app.logic.Durations
import com.meowvoice.app.logic.Formats
import com.meowvoice.app.timer.Timers
import kotlinx.coroutines.delay

/** 今の時刻。秒が変わるころに更新する */
@Composable
fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(200)
        }
    }
    return now
}

/** タイマーの一覧と、声の指示の履歴（見本の②） */
@Composable
fun TimerList(
    timers: List<TimerItem>,
    history: List<VoiceLog>,
    playing: String?,
    onAddMinute: (TimerItem) -> Unit,
    onStop: (TimerItem) -> Unit,
    onPlay: (VoiceLog) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val now = rememberNow()
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (timer in timers) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.card)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(Timers.title(context, timer), color = c.textSub, fontSize = 13.sp)
                    Text(
                        Formats.remaining(if (timer.ringing) 0 else timer.endAt - now),
                        color = c.text,
                        fontSize = 38.sp,
                        lineHeight = 46.sp,
                        style = tabular,
                        maxLines = 1,
                    )
                }
                PillButton(stringResource(R.string.plus_minute), { onAddMinute(timer) }, background = c.accentSoft, horizontal = 14.dp)
                PillButton(stringResource(R.string.stop), { onStop(timer) }, color = c.onStrong, background = c.strong)
            }
        }

        if (history.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    stringResource(R.string.history_title),
                    color = c.textSub,
                    fontSize = 13.sp,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(R.string.history_note), color = c.textSub, fontSize = 11.sp)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card)) {
                history.forEachIndexed { index, log ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(log.text, color = c.text, fontSize = 15.sp)
                            Text(Formats.time(log.created), color = c.textSub, fontSize = 11.sp)
                        }
                        PlayButton(playing == log.audio) { onPlay(log) }
                    }
                }
            }
        }
    }
}

/** 声でタイマーを始めたあとの帯。[onToMemo] はメモのボタンから始めたときは null */
@Composable
fun StartedBar(seconds: Int, onUndo: () -> Unit, onToMemo: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = LocalColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.snack)
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Text(
            stringResource(R.string.timer_started, Durations.label(seconds)),
            color = androidx.compose.ui.graphics.Color.White,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
            PillButton(stringResource(R.string.cancel_action), onUndo, color = c.snackAction, horizontal = 12.dp)
            if (onToMemo != null) {
                PillButton(stringResource(R.string.to_memo), onToMemo, color = c.snackAction, horizontal = 12.dp)
            }
        }
    }
}

/** 「手で追加」 */
@Composable
fun AddTimerDialog(onDismiss: () -> Unit, onStart: (String, Int) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var hours by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    var seconds by rememberSaveable { mutableStateOf("") }
    val total = remember(hours, minutes, seconds) {
        (hours.toIntOrNull() ?: 0) * 3600 + (minutes.toIntOrNull() ?: 0) * 60 + (seconds.toIntOrNull() ?: 0)
    }
    val valid = total in 1..Durations.MAX_SECONDS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_timer_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    name, { name = it.take(20) },
                    label = { Text(stringResource(R.string.timer_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable
                    fun number(value: String, label: Int, set: (String) -> Unit) = OutlinedTextField(
                        value,
                        { set(it.filter(Char::isDigit).take(3)) },
                        label = { Text(stringResource(label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    number(hours, R.string.hours) { hours = it }
                    number(minutes, R.string.minutes) { minutes = it }
                    number(seconds, R.string.seconds) { seconds = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(name.trim(), total) }, enabled = valid) {
                Text(stringResource(R.string.start_timer))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
