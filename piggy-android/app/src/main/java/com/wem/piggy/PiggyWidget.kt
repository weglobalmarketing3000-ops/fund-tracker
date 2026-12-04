package com.wem.piggy

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import kotlinx.coroutines.delay

class PiggyWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { draw(ctx, mgr, it) }
        SyncWorker.schedule(ctx)
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle) {
        draw(ctx, mgr, id)
    }

    override fun onEnabled(ctx: Context) {
        SyncWorker.schedule(ctx)
        SyncWorker.syncNow(ctx)
    }

    companion object {
        private const val PIG_PX = 300

        fun ids(ctx: Context): IntArray =
            AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, PiggyWidget::class.java))

        private fun isWide(mgr: AppWidgetManager, id: Int): Boolean =
            mgr.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) >= 220

        private fun views(ctx: Context, mgr: AppWidgetManager, id: Int, total: Double, orders: Int,
                          coin: Float? = null, squish: Float = 0f, sparkle: Float = 0f): RemoteViews {
            val store = Store(ctx)
            val rv = RemoteViews(ctx.packageName, if (isWide(mgr, id)) R.layout.widget_wide else R.layout.widget_small)
            rv.setImageViewBitmap(R.id.pig, PiggyRenderer.render(PIG_PX, coin, squish, sparkle))
            rv.setTextViewText(R.id.total, Store.money(total))
            rv.setTextViewText(R.id.today, "今日 +$orders 单")
            rv.setTextViewText(R.id.updated, Store.updatedLabel(store.updatedAt))
            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            rv.setOnClickPendingIntent(R.id.root, open)
            return rv
        }

        fun draw(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val s = Store(ctx)
            mgr.updateAppWidget(id, views(ctx, mgr, id, s.total, s.orders))
        }

        fun drawAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            ids(ctx).forEach { draw(ctx, mgr, it) }
        }

        /** Plays one coin drop per new order (max 5), the total counting up as coins land. */
        suspend fun playDrops(ctx: Context, fromTotal: Double, toTotal: Double, orders: Int, coins: Int) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val widgetIds = ids(ctx)
            if (widgetIds.isEmpty()) return
            val n = coins.coerceIn(1, 5)
            for (i in 0 until n) {
                val start = fromTotal + (toTotal - fromTotal) * i / n
                val end = fromTotal + (toTotal - fromTotal) * (i + 1) / n
                // fall
                for (f in 0..6) {
                    val t = f / 6f
                    widgetIds.forEach { mgr.updateAppWidget(it, views(ctx, mgr, it, start, orders, coin = t)) }
                    delay(70)
                }
                // land: squish + sparkle + count up
                for (f in 1..6) {
                    val t = f / 6f
                    val shown = start + (end - start) * (1 - (1 - t) * (1 - t))
                    widgetIds.forEach {
                        mgr.updateAppWidget(it, views(ctx, mgr, it, shown, orders, squish = t, sparkle = t))
                    }
                    delay(70)
                }
            }
            widgetIds.forEach { draw(ctx, mgr, it) }
        }
    }
}
