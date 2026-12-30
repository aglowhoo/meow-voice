package com.meowvoice.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meowvoice.app.R
import com.meowvoice.app.data.Memo
import com.meowvoice.app.data.TextState
import com.meowvoice.app.logic.Durations
import com.meowvoice.app.logic.Formats
import java.time.YearMonth

/** 本文の代わりに出す説明。本文があれば null */
@Composable
fun memoNotice(memo: Memo, modelReady: Boolean): String? = when {
    memo.text.isNotBlank() -> null
    memo.state == TextState.FAILED -> stringResource(R.string.transcribe_failed)
    memo.state == TextState.DONE -> stringResource(R.string.no_speech)
    modelReady -> stringResource(R.string.transcribing)
    else -> stringResource(R.string.not_transcribed)
}

@Composable
fun memoMeta(memo: Memo) = "${Formats.time(memo.created)}　${Formats.length(memo.durationMs)}"

/** メモの一覧（見本の①）。[query] が null でなければ検索中 */
@Composable
fun MemoList(
    memos: List<Memo>,
    query: String?,
    playing: String?,
    modelReady: Boolean,
    onOpen: (Memo) -> Unit,
    onPlay: (Memo) -> Unit,
    onMakeTimer: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalColors.current
    val shown = remember(memos, query) {
        val words = query.orEmpty().trim()
        if (words.isEmpty()) memos else memos.filter { it.text.contains(words, ignoreCase = true) }
    }
    if (shown.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                stringResource(if (memos.isEmpty()) R.string.empty_memos else R.string.search_none),
                color = c.textSub,
                fontSize = 14.sp,
            )
        }
        return
    }
    // 月の見出しと、左の日付の欄は Meow Note と同じ形
    val months = remember(shown) { shown.groupBy { YearMonth.from(Formats.date(it.created)) }.entries.toList() }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for ((month, list) in months) {
            item(key = "month-$month") {
                Text(
                    "%d / %02d".format(month.year, month.monthValue),
                    color = c.textSub,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                )
            }
            items(list, key = { it.id }) { memo ->
                MemoCard(memo, playing == memo.audio, modelReady, { onOpen(memo) }, { onPlay(memo) }, onMakeTimer)
            }
        }
    }
}

@Composable
private fun MemoCard(
    memo: Memo,
    playing: Boolean,
    modelReady: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onMakeTimer: (Int) -> Unit,
) {
    val c = LocalColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.widthIn(min = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%02d".format(Formats.date(memo.created).dayOfMonth), color = c.accent, fontSize = 20.sp, maxLines = 1)
            Text(Formats.time(memo.created), color = c.textSub, fontSize = 11.sp, maxLines = 1)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val notice = memoNotice(memo, modelReady)
            Text(
                notice ?: memo.text,
                color = if (notice == null) c.text else c.textSub,
                fontSize = 15.sp,
                lineHeight = 24.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(Formats.length(memo.durationMs), color = c.textSub, fontSize = 11.sp)
            memo.suggest?.let { seconds ->
                PillButton(
                    stringResource(R.string.make_timer, Durations.label(seconds)),
                    onClick = { onMakeTimer(seconds) },
                    border = c.accent,
                    horizontal = 14.dp,
                    fontSize = 13.sp,
                )
            }
        }
        PlayButton(playing, onPlay)
    }
}

/** 再生と停止。押せる範囲は 44dp、丸い地は 34dp */
@Composable
fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(34.dp).background(c.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(
                if (playing) Icons.stop else Icons.play,
                contentDescription = stringResource(if (playing) R.string.play_stop else R.string.play),
                tint = c.accent,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/** 検索中の見出し */
@Composable
fun SearchHeader(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val c = LocalColors.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(Icons.back, stringResource(R.string.search_close), onClose)
        Box(
            Modifier.weight(1f).height(42.dp).clip(CircleShape).background(c.card).padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) Text(stringResource(R.string.search_hint), color = c.textSub, fontSize = 15.sp)
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = TextStyle(color = c.text, fontSize = 15.sp, fontFamily = GenInterface),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (query.isNotEmpty()) {
            RoundIconButton(Icons.close, stringResource(R.string.search_clear), { onQuery("") }, tint = c.textSub)
        } else {
            Spacer(Modifier.width(8.dp))
        }
    }
}
