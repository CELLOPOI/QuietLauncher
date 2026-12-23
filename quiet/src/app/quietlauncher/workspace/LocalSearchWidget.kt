package app.quietlauncher.workspace

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.R

class LocalSearchWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val intent = Intent(context, LawnchairLauncher::class.java).apply {
            action = ACTION_OPEN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val search = PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val views = RemoteViews(context.packageName, R.layout.quiet_local_search_widget).apply {
            setOnClickPendingIntent(R.id.quiet_local_search_button, search)
        }
        manager.updateAppWidget(ids, views)
    }

    companion object {
        const val ACTION_OPEN = "app.quietlauncher.action.OPEN_LOCAL_SEARCH"
    }
}
