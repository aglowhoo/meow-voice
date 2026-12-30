package com.meowvoice.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowvoice.app.MeowApp
import com.meowvoice.app.R
import com.meowvoice.app.record.RecState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab { MEMO, TIMER }

/** 「取り消す」を出しておく時間 */
const val STARTED_BAR_MS = 10_000L

/** 上の切り替えか左右のスワイプで、メモとタイマーを行き来する */
@Composable
fun MainScreen(
    tab: Tab,
    onTab: (Tab) -> Unit,
    query: String?,
    onQuery: (String?) -> Unit,
    onSpeak: () -> Unit,
    onOpenMemo: (Long) -> Unit,
    onSettings: () -> Unit,
    onAddTimer: () -> Unit,
) {
    val c = LocalColors.current
    val app = LocalContext.current.applicationContext as MeowApp
    val memos by app.store.memos.collectAsStateWithLifecycle()
    val timers by app.store.timers.collectAsStateWithLifecycle()
    val history by app.store.history.collectAsStateWithLifecycle()
    val started by app.recording.started.collectAsStateWithLifecycle()
    val state by app.recording.state.collectAsStateWithLifecycle()
    val playing by Player.playing.collectAsStateWithLifecycle()

    val pager = rememberPagerState(initialPage = tab.ordinal) { Tab.entries.size }
    val scope = rememberCoroutineScope()
    val report by rememberUpdatedState(onTab)
    // 通知などから指定されたタブへ移る
    LaunchedEffect(tab) {
        if (pager.settledPage != tab.ordinal) pager.animateScrollToPage(tab.ordinal)
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { report(Tab.entries[it]) }
    }
    val searching = query != null && pager.currentPage == Tab.MEMO.ordinal

    BackHandler(enabled = query != null) { onQuery(null) }

    started?.let {
        LaunchedEffect(it) {
            delay(STARTED_BAR_MS)
            app.recording.dismissStarted()
        }
    }

    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            if (searching) {
                SearchHeader(query.orEmpty(), onQuery) { onQuery(null) }
            } else {
                Row(
                    Modifier.fillMaxWidth().height(56.dp).padding(start = 18.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.header_title),
                        color = c.text,
                        fontSize = 15.sp,
                        letterSpacing = 3.sp,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (pager.currentPage == Tab.MEMO.ordinal) {
                        RoundIconButton(Icons.search, stringResource(R.string.search), { onQuery("") })
                    }
                    RoundIconButton(Icons.settings, stringResource(R.string.settings), onSettings)
                }
                Row(Modifier.padding(start = 18.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    for (entry in Tab.entries) {
                        TopTab(
                            stringResource(if (entry == Tab.MEMO) R.string.title_memo else R.string.title_timer),
                            selected = pager.targetPage == entry.ordinal,
                        ) { scope.launch { pager.animateScrollToPage(entry.ordinal) } }
                    }
                }
            }

            HorizontalPager(pager, Modifier.weight(1f), userScrollEnabled = !searching) { page ->
                when (Tab.entries[page]) {
                    Tab.MEMO -> MemoList(
                        memos = memos,
                        query = query,
                        playing = playing,
                        modelReady = app.transcriber.ready,
                        onOpen = { onOpenMemo(it.id) },
                        onPlay = { Player.toggle(app.store.audio(it.audio)) },
                        onMakeTimer = app.recording::startFromMemo,
                    )
                    Tab.TIMER -> TimerList(
                        timers = timers,
                        history = history,
                        playing = playing,
                        onAddMinute = { app.timers.addMinute(it.id) },
                        onStop = { app.timers.stop(it.id) },
                        onPlay = { Player.toggle(app.store.audio(it.audio)) },
                    )
                }
            }

            started?.let {
                StartedBar(
                    seconds = it.seconds,
                    onUndo = app.recording::undoStarted,
                    onToMemo = if (it.historyId != null) app.recording::startedToMemo else null,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }

            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeakButton(onSpeak, Modifier.weight(1f))
                // タイマーの側だけ「手で追加」を右に出す
                AnimatedVisibility(
                    visible = pager.currentPage == Tab.TIMER.ordinal,
                    enter = expandHorizontally() + fadeIn(),
                    exit = shrinkHorizontally() + fadeOut(),
                ) {
                    RoundIconButton(
                        Icons.add,
                        stringResource(R.string.add_manual),
                        onAddTimer,
                        modifier = Modifier.padding(start = 8.dp),
                        iconSize = 22.dp,
                        background = c.card,
                    )
                }
            }
        }

        if (state != RecState.Idle) {
            Box(
                Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(Unit) {},
                contentAlignment = Alignment.BottomCenter,
            ) {
                BackHandler { app.recording.cancel() }
                RecordPanel(state, onStop = app.recording::stop, onCancel = app.recording::cancel)
            }
        }
    }
}

@Composable
private fun TopTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    Box(
        Modifier
            .widthIn(min = 64.dp)
            .height(44.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .drawBehind {
                if (selected) {
                    val line = 2.dp.toPx()
                    drawRect(c.accent, Offset(0f, size.height - line), Size(size.width, line))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) c.text else c.textSub, fontSize = 15.sp)
    }
}
