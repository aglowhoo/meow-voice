package com.meowvoice.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.SystemClock
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.meowvoice.app.MainActivity
import com.meowvoice.app.MeowApp
import com.meowvoice.app.PanelActivity
import com.meowvoice.app.R
import com.meowvoice.app.data.ThemeChoice
import com.meowvoice.app.data.TimerItem
import com.meowvoice.app.timer.Timers

/** 横に広げると「話す」ボタンの右に残り時間を出す（見本の④） */
private const val WIDE_DP = 200f

class VoiceWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = build(context)
        for (id in ids) manager.updateAppWidget(id, views)
    }

    companion object {
        private val rows = listOf(
            Triple(R.id.row1, R.id.name1, R.id.time1),
            Triple(R.id.row2, R.id.name2, R.id.time2),
        )

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VoiceWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(context)
            for (id in ids) manager.updateAppWidget(id, views)
        }

        private fun build(context: Context): RemoteViews {
            val app = context.applicationContext as MeowApp
            val speak = PendingIntent.getActivity(
                context, 3, PanelActivity.speakIntent(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val small = RemoteViews(context.packageName, R.layout.widget_small)
            small.setOnClickPendingIntent(R.id.speak, speak)

            val wide = RemoteViews(context.packageName, R.layout.widget_wide)
            wide.setOnClickPendingIntent(R.id.speak, speak)
            fillTimers(context, wide, app.store.timers.value, speak)
            tint(context, app.prefs.theme, small, wide)

            return RemoteViews(mapOf(SizeF(40f, 40f) to small, SizeF(WIDE_DP, 40f) to wide))
        }

        private fun fillTimers(context: Context, views: RemoteViews, timers: List<TimerItem>, speak: PendingIntent) {
            val now = System.currentTimeMillis()
            val empty = timers.isEmpty()
            views.setViewVisibility(R.id.empty, if (empty) View.VISIBLE else View.GONE)
            rows.forEachIndexed { i, (row, name, time) ->
                val timer = timers.getOrNull(i)
                views.setViewVisibility(row, if (timer == null) View.GONE else View.VISIBLE)
                if (timer == null) return@forEachIndexed
                views.setTextViewText(name, Timers.title(context, timer))
                // 残り時間はランチャー側で数える。鳴っている間は 00:00 で止める
                val left = if (timer.ringing) 0 else maxOf(timer.endAt - now, 0)
                views.setChronometerCountDown(time, true)
                views.setChronometer(time, SystemClock.elapsedRealtime() + left, null, !timer.ringing)
            }
            val open = if (empty) speak else PendingIntent.getActivity(
                context, 4,
                Intent(context, MainActivity::class.java)
                    .setAction(MainActivity.ACTION_SHOW_TIMERS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.info, open)
        }

        /** アプリのテーマの設定に合わせて色を入れる。「端末に合わせる」のときは、明るいときと暗いときの両方を渡す */
        private fun tint(context: Context, theme: ThemeChoice, small: RemoteViews, wide: RemoteViews) {
            fun themed(night: Int): Context {
                val config = Configuration(context.resources.configuration)
                config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                return context.createConfigurationContext(config)
            }
            val light = themed(if (theme == ThemeChoice.DARK) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
            val dark = themed(if (theme == ThemeChoice.LIGHT) Configuration.UI_MODE_NIGHT_NO else Configuration.UI_MODE_NIGHT_YES)

            fun RemoteViews.background(id: Int, color: Int) = setColorStateList(
                id, "setBackgroundTintList",
                ColorStateList.valueOf(light.getColor(color)), ColorStateList.valueOf(dark.getColor(color)),
            )
            fun RemoteViews.textColor(id: Int, color: Int) =
                setColorInt(id, "setTextColor", light.getColor(color), dark.getColor(color))

            for (views in listOf(small, wide)) {
                views.background(R.id.speak, R.color.accent)
                views.setColorInt(R.id.speak, "setColorFilter", light.getColor(R.color.on_accent), dark.getColor(R.color.on_accent))
            }
            wide.background(R.id.root, R.color.bg)
            wide.textColor(R.id.empty, R.color.text_sub)
            for ((_, name, time) in rows) {
                wide.textColor(name, R.color.text_sub)
                wide.textColor(time, R.color.text)
            }
        }
    }
}
