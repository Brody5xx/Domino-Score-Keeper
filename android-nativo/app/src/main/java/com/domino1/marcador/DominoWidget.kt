package com.domino1.marcador

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import org.json.JSONObject

/** Widget de la pantalla de inicio: muestra el marcador de la partida actual. */
class DominoWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) manager.updateAppWidget(id, build(context))
    }

    companion object {
        fun refresh(ctx: Context) {
            try {
                val m = AppWidgetManager.getInstance(ctx)
                val ids = m.getAppWidgetIds(ComponentName(ctx, DominoWidget::class.java))
                if (ids.isEmpty()) return
                val rv = build(ctx)
                for (id in ids) m.updateAppWidget(id, rv)
            } catch (_: Throwable) {}
        }

        private fun build(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_score)
            try {
                val saved = ctx.getSharedPreferences("domino", Context.MODE_PRIVATE).getString("state", null)
                if (saved != null) {
                    val s = parseState(JSONObject(saved), "es")
                    val t = Str(s.lang)
                    val totals = computeTotals(s.entries)
                    val a = s.players.getOrNull(0)
                    val b = s.players.getOrNull(1)
                    if (a != null) {
                        rv.setTextViewText(R.id.n1, translatePlayerName(a.name, t))
                        rv.setTextColor(R.id.n1, Color.parseColor(a.color))
                        rv.setTextViewText(R.id.s1, (totals[a.id] ?: 0).toString())
                    }
                    if (b != null) {
                        rv.setTextViewText(R.id.n2, translatePlayerName(b.name, t))
                        rv.setTextColor(R.id.n2, Color.parseColor(b.color))
                        rv.setTextViewText(R.id.s2, (totals[b.id] ?: 0).toString())
                    }
                    rv.setTextViewText(R.id.meta, "DOMINO #1  ·  " + t.gameTarget + " " + s.target)
                }
            } catch (_: Throwable) {}
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.root, open)
            return rv
        }
    }
}
