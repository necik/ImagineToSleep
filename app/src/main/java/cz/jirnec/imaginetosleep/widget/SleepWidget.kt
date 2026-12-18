package cz.jirnec.imaginetosleep.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import cz.jirnec.imaginetosleep.R
import cz.jirnec.imaginetosleep.app
import cz.jirnec.imaginetosleep.localized
import cz.jirnec.imaginetosleep.sleep.SleepService
import cz.jirnec.imaginetosleep.ui.formatDuration

/** One tap starts reading with the last chosen duration, another tap stops it. */
class SleepWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            manager.updateAppWidget(ComponentName(context, SleepWidget::class.java), views(context))
        }

        private fun views(context: Context): RemoteViews {
            val settings = context.app.prefs.current
            val texts = context.localized(settings.language)
            val running = SleepService.state.value != null
            val click = PendingIntent.getForegroundService(
                context, 0,
                Intent(context, SleepService::class.java).setAction(SleepService.ACTION_TOGGLE),
                PendingIntent.FLAG_IMMUTABLE,
            )
            return RemoteViews(context.packageName, R.layout.widget).apply {
                setTextViewText(R.id.widget_title, texts.getString(if (running) R.string.stop else R.string.fall_asleep))
                setTextViewText(
                    R.id.widget_sub,
                    if (running) texts.getString(R.string.notif_running)
                    else formatDuration(texts.resources, settings.durationMin * 60_000L),
                )
                setOnClickPendingIntent(R.id.widget_root, click)
            }
        }
    }
}
