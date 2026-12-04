package com.wem.piggy

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

/** Reads the sheet every 30 minutes; new orders make coins drop. */
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val store = Store(applicationContext)
        if (store.sheetUrl.isBlank()) return Result.success()
        val r = try { Store.fetch(store.sheetUrl) } catch (e: Exception) { null } ?: return Result.retry()

        val oldTotal = store.total
        val oldOrders = store.orders
        val firstSync = store.updatedAt == 0L
        store.total = r.total
        store.orders = r.ordersToday
        store.updatedAt = System.currentTimeMillis()

        if (!firstSync && r.total > oldTotal + 0.001) {
            // Orders reset at midnight, so count only increases
            val newOrders = (r.ordersToday - oldOrders).takeIf { it > 0 } ?: 1
            PiggyWidget.playDrops(applicationContext, oldTotal, r.total, r.ordersToday, newOrders)
        } else {
            PiggyWidget.drawAll(applicationContext)
        }
        return Result.success()
    }

    companion object {
        private val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(30, TimeUnit.MINUTES).setConstraints(net).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("piggy-sync", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun syncNow(ctx: Context) {
            val req = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(net).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork("piggy-now", ExistingWorkPolicy.REPLACE, req)
        }
    }
}
