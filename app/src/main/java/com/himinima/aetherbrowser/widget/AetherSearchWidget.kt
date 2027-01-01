package com.himinima.aetherbrowser.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.himinima.aetherbrowser.Loc
import com.himinima.aetherbrowser.MainActivity
import com.himinima.aetherbrowser.R
import com.himinima.aetherbrowser.data.Settings

class AetherSearchWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Loc.init(context)
        val hint = Loc.translate("Поиск в ${Settings.engine.title}")
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_search)
            views.setTextViewText(R.id.widget_hint, hint)
            views.setOnClickPendingIntent(R.id.widget_root, openSearch(context))
            views.setOnClickPendingIntent(R.id.widget_hint, openSearch(context))
            views.setOnClickPendingIntent(R.id.widget_mascot, openSearch(context))
            views.setOnClickPendingIntent(R.id.widget_mic, openVoice(context))
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    private fun openVoice(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_VOICE_SEARCH, true)
        }
        return PendingIntent.getActivity(
            context,
            8,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openSearch(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_FOCUS_SEARCH, true)
        }
        return PendingIntent.getActivity(
            context,
            7,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
