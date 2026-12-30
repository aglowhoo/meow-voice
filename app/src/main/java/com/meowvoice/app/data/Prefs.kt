package com.meowvoice.app.data

import android.content.Context

/** 保存する値なので順番を変えない */
enum class ThemeChoice { SYSTEM, LIGHT, DARK }

class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var theme: ThemeChoice
        get() = ThemeChoice.entries.getOrElse(prefs.getInt("theme", 0)) { ThemeChoice.SYSTEM }
        set(value) = prefs.edit().putInt("theme", value.ordinal).apply()

    /** 常駐通知。初めはオフ */
    var standby: Boolean
        get() = prefs.getBoolean("standby", false)
        set(value) = prefs.edit().putBoolean("standby", value).apply()
}
