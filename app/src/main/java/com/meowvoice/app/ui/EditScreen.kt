package com.meowvoice.app.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowvoice.app.MeowApp
import com.meowvoice.app.R
import com.meowvoice.app.data.Memo
import com.meowvoice.app.logic.Durations
import com.meowvoice.app.logic.Judge
import java.io.File

/** 1件のメモ：文字の編集、再生、共有、削除 */
@Composable
fun EditScreen(id: Long, onClose: () -> Unit) {
    val c = LocalColors.current
    val context = LocalContext.current
    val app = context.applicationContext as MeowApp
    val memos by app.store.memos.collectAsStateWithLifecycle()
    val playing by Player.playing.collectAsStateWithLifecycle()
    val memo = memos.firstOrNull { it.id == id }
    if (memo == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    // null の間は、手を付けていない（文字起こしの結果がそのまま出る）
    var draft by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var shareMenu by rememberSaveable { mutableStateOf(false) }

    fun save() {
        val text = draft ?: return
        val current = app.store.memo(id) ?: return
        if (text != current.text) app.store.setMemoText(id, text, Judge.suggestion(text))
    }

    val close = {
        save()
        Player.stop()
        onClose()
    }
    BackHandler(onBack = close)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { save() }
    DisposableEffect(Unit) { onDispose { save() } }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        ScreenHeader(stringResource(R.string.title_memo), close) {
            Box {
                RoundIconButton(Icons.share, stringResource(R.string.share), { shareMenu = true })
                DropdownMenu(shareMenu, { shareMenu = false }) {
                    val text = draft ?: memo.text
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share_text)) },
                        enabled = text.isNotBlank(),
                        onClick = { shareMenu = false; shareText(context, text) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share_audio)) },
                        onClick = { shareMenu = false; shareAudio(context, app.store.audio(memo.audio)) },
                    )
                }
            }
            RoundIconButton(Icons.delete, stringResource(R.string.delete), { confirmDelete = true })
        }

        val notice = memoNotice(memo, app.transcriber.ready)
        BasicTextField(
            draft ?: memo.text,
            { draft = it },
            textStyle = TextStyle(color = c.text, fontSize = 17.sp, lineHeight = 28.sp, fontFamily = GenInterface),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            decorationBox = { inner ->
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(c.card).padding(16.dp)) {
                    if ((draft ?: memo.text).isEmpty() && notice != null) Text(notice, color = c.textSub, fontSize = 16.sp)
                    inner()
                }
            },
        )

        Meta(memo, playing == memo.audio) { Player.toggle(app.store.audio(memo.audio)) }

        memo.suggest?.let { seconds ->
            PillButton(
                stringResource(R.string.make_timer, Durations.label(seconds)),
                onClick = {
                    app.recording.startFromMemo(seconds)
                    close()
                },
                border = c.accent,
                modifier = Modifier.padding(start = 16.dp, bottom = 16.dp),
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_body)) },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    draft = null
                    Player.stop()
                    app.store.deleteMemo(id)
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Meta(memo: Memo, playing: Boolean, onPlay: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(memoMeta(memo), color = LocalColors.current.textSub, fontSize = 13.sp, modifier = Modifier.weight(1f))
        PlayButton(playing, onPlay)
    }
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}

private fun shareAudio(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(if (file.name.endsWith(".m4a")) "audio/mp4" else "audio/wav")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, null))
}
