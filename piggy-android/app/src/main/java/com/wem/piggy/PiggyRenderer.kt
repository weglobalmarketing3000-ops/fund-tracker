package com.wem.piggy

import android.graphics.*

/**
 * Draws the cute piggy bank into a bitmap.
 * Widgets can't run real animations, so a coin drop is played as a short series of these frames.
 *
 * coin: 0..1 progress of a falling coin (null = no coin)
 * squish: 0..1 bounce of the body when the coin lands
 * sparkle: 0..1 sparkle burst after landing
 */
object PiggyRenderer {
    private const val W = 120f
    private const val H = 108f

    fun render(widthPx: Int, coin: Float? = null, squish: Float = 0f, sparkle: Float = 0f): Bitmap {
        val heightPx = (widthPx * H / W).toInt()
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = widthPx / W
        c.scale(s, s)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // ground shadow
        p.color = Color.argb(20, 0, 0, 0)
        c.drawOval(RectF(20f, 95f, 100f, 105f), p)

        // body squish: wider and shorter around the feet line
        val k = squishCurve(squish)
        c.save()
        c.scale(1f + 0.08f * k, 1f - 0.10f * k, 60f, 97f)

        // legs
        p.color = Color.parseColor("#FF9FB8")
        c.drawRoundRect(RectF(30f, 80f, 44f, 98f), 7f, 7f, p)
        c.drawRoundRect(RectF(76f, 80f, 90f, 98f), 7f, 7f, p)

        // curly tail
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        }
        stroke.color = Color.parseColor("#FF8FAB"); stroke.strokeWidth = 3.5f
        c.drawPath(Path().apply { moveTo(104f, 60f); quadTo(114f, 56f, 112f, 66f); quadTo(110f, 74f, 104f, 68f) }, stroke)

        // ears
        p.color = Color.parseColor("#FF9FB8")
        c.drawPath(Path().apply { moveTo(28f, 38f); quadTo(22f, 10f, 48f, 26f); close() }, p)
        c.drawPath(Path().apply { moveTo(92f, 38f); quadTo(98f, 10f, 72f, 26f); close() }, p)

        // body with soft gradient
        p.shader = RadialGradient(
            48f, 40f, 60f,
            intArrayOf(Color.parseColor("#FFD3DE"), Color.parseColor("#FF9FB8")),
            null, Shader.TileMode.CLAMP
        )
        c.drawOval(RectF(14f, 26f, 106f, 98f), p)
        p.shader = null

        // coin slot
        p.color = Color.parseColor("#D9657F")
        c.drawRoundRect(RectF(48f, 27f, 72f, 32f), 2.5f, 2.5f, p)

        // shine
        p.color = Color.argb(90, 255, 255, 255)
        c.drawOval(RectF(32f, 37f, 56f, 51f), p)

        // happy closed eyes
        stroke.color = Color.parseColor("#5A3A44"); stroke.strokeWidth = 3f
        c.drawPath(Path().apply { moveTo(36f, 56f); quadTo(41f, 50f, 46f, 56f) }, stroke)
        c.drawPath(Path().apply { moveTo(74f, 56f); quadTo(79f, 50f, 84f, 56f) }, stroke)

        // blush
        p.color = Color.argb(140, 255, 122, 156)
        c.drawOval(RectF(26f, 62f, 38f, 70f), p)
        c.drawOval(RectF(82f, 62f, 94f, 70f), p)

        // snout
        p.color = Color.parseColor("#FF8FAB")
        c.drawOval(RectF(47f, 60f, 73f, 80f), p)
        p.color = Color.parseColor("#C2506C")
        c.drawOval(RectF(52.4f, 66.4f, 57.6f, 73.6f), p)
        c.drawOval(RectF(62.4f, 66.4f, 67.6f, 73.6f), p)

        c.restore()

        // falling coin, fades as it enters the slot
        if (coin != null) {
            val t = coin.coerceIn(0f, 1f)
            val y = -10f + (t * t) * 38f
            val alpha = if (t < 0.85f) 255 else ((1f - (t - 0.85f) / 0.15f) * 255).toInt()
            drawCoin(c, 60f, y, alpha)
        }

        if (sparkle > 0f) drawSparkles(c, sparkle)
        return bmp
    }

    private fun squishCurve(t: Float): Float {
        if (t <= 0f || t >= 1f) return 0f
        // press down, then spring back with a small overshoot
        if (t < 0.4f) return t / 0.4f
        val u = (t - 0.4f) / 0.6f
        return ((1f - u) * kotlin.math.cos(u * 1.5 * Math.PI)).toFloat()
    }

    private fun drawCoin(c: Canvas, cx: Float, cy: Float, alpha: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(cx - 4f, cy - 4f, 14f,
            intArrayOf(Color.parseColor("#FFE38A"), Color.parseColor("#F0A81C")), null, Shader.TileMode.CLAMP)
        p.alpha = alpha
        c.drawCircle(cx, cy, 11f, p)
        p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Color.parseColor("#E29A10"); p.alpha = alpha
        c.drawCircle(cx, cy, 11f, p)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; this.alpha = alpha; textSize = 13f; textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        c.drawText("$", cx, cy + 4.6f, tp)
    }

    private fun drawSparkles(c: Canvas, t: Float) {
        val alpha = ((if (t < 0.5f) t / 0.5f else (1f - t) / 0.5f) * 255).toInt().coerceIn(0, 255)
        val scale = 0.4f + t
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFC94A"); this.alpha = alpha }
        star(c, p, 60f, 16f, 7f * scale)
        star(c, p, 86f, 22f, 5f * scale)
        star(c, p, 36f, 20f, 4.5f * scale)
    }

    private fun star(c: Canvas, p: Paint, x: Float, y: Float, r: Float) {
        val q = r * 0.3f
        c.drawPath(Path().apply {
            moveTo(x, y - r); lineTo(x + q, y - q); lineTo(x + r, y); lineTo(x + q, y + q)
            lineTo(x, y + r); lineTo(x - q, y + q); lineTo(x - r, y); lineTo(x - q, y - q); close()
        }, p)
    }
}
