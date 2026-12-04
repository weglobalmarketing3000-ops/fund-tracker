package com.wem.piggy

import android.animation.ValueAnimator
import android.app.Activity
import android.os.Bundle
import android.view.animation.LinearInterpolator
import android.widget.*
import androidx.work.WorkInfo
import androidx.work.WorkManager

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var pig: ImageView
    private lateinit var total: TextView
    private lateinit var today: TextView
    private lateinit var updated: TextView
    private var shownTotal = 0.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = Store(this)
        pig = findViewById(R.id.pig)
        total = findViewById(R.id.total)
        today = findViewById(R.id.today)
        updated = findViewById(R.id.updated)
        val url = findViewById<EditText>(R.id.sheetUrl)
        url.setText(store.sheetUrl)

        findViewById<Button>(R.id.save).setOnClickListener {
            store.sheetUrl = url.text.toString()
            Toast.makeText(this, "已保存，正在同步", Toast.LENGTH_SHORT).show()
            SyncWorker.schedule(this); SyncWorker.syncNow(this)
        }
        findViewById<Button>(R.id.refresh).setOnClickListener {
            if (store.sheetUrl.isBlank()) toast("先粘贴表格链接") else { SyncWorker.syncNow(this); toast("同步中…") }
        }
        // Demo only: plays the animation without changing saved numbers
        findViewById<Button>(R.id.test).setOnClickListener { dropCoin(shownTotal, shownTotal + 4.2, fake = true) }

        // When a sync finishes, animate if the total went up
        WorkManager.getInstance(this).getWorkInfosForUniqueWorkLiveData("piggy-now").observeForever { infos ->
            if (infos.any { it.state == WorkInfo.State.SUCCEEDED }) refresh(animate = true)
        }
        SyncWorker.schedule(this)
        refresh(animate = false)
    }

    override fun onResume() { super.onResume(); refresh(animate = true) }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun refresh(animate: Boolean) {
        today.text = "今日 +${store.orders} 单"
        updated.text = Store.updatedLabel(store.updatedAt)
        if (animate && store.total > shownTotal + 0.001 && shownTotal > 0) dropCoin(shownTotal, store.total, fake = false)
        else { shownTotal = store.total; total.text = Store.money(shownTotal); pig.setImageBitmap(PiggyRenderer.render(600)) }
    }

    private fun dropCoin(from: Double, to: Double, fake: Boolean) {
        ValueAnimator.ofFloat(0f, 2f).apply {
            duration = 1100
            interpolator = LinearInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                if (v < 1f) pig.setImageBitmap(PiggyRenderer.render(600, coin = v))
                else {
                    val t = v - 1f
                    pig.setImageBitmap(PiggyRenderer.render(600, squish = t, sparkle = t))
                    total.text = Store.money(from + (to - from) * (1 - (1 - t) * (1 - t)))
                }
            }
            doOnEnd { if (!fake) shownTotal = to; total.text = Store.money(if (fake) from else to) }
            start()
        }
    }

    private fun ValueAnimator.doOnEnd(f: () -> Unit) = addListener(object : android.animation.AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: android.animation.Animator) = f()
    })
}
