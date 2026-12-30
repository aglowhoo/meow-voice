package com.meowvoice.app.ui

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 録音の再生。鳴らすのは1つだけ。メインのスレッドから使う */
object Player {
    private var player: MediaPlayer? = null
    private val _playing = MutableStateFlow<String?>(null)

    /** 再生しているファイル名。止まっていれば null */
    val playing: StateFlow<String?> = _playing

    fun toggle(file: File) {
        val same = _playing.value == file.name
        stop()
        if (same) return
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setDataSource(file.path)
                setOnCompletionListener { this@Player.stop() }
                prepare()
                start()
            }
        }.getOrNull()
        if (player != null) _playing.value = file.name
    }

    fun stop() {
        player?.release()
        player = null
        _playing.value = null
    }
}
