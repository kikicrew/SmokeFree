package com.my.smokefree

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import kotlin.math.min

/** 칩들을 왼쪽부터 채우고 넘치면 다음 줄로 */
class FlowLayout(context: Context, private val gap: Int) : ViewGroup(context) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val max = MeasureSpec.getSize(widthMeasureSpec)
        val childW = MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST)
        val childH = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        for (i in 0 until childCount) getChildAt(i).measure(childW, childH)
        setMeasuredDimension(max, arrange(max, false))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        arrange(r - l, true)
    }

    private fun arrange(max: Int, place: Boolean): Int {
        var x = 0
        var y = 0
        var rowHeight = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val w = child.measuredWidth
            val h = child.measuredHeight
            if (x > 0 && x + w > max) {
                x = 0
                y += rowHeight + gap
                rowHeight = 0
            }
            if (place) child.layout(x, y, x + w, y + h)
            x += w + gap
            rowHeight = maxOf(rowHeight, h)
        }
        return y + rowHeight
    }
}

/** 둥근 진행 막대 */
class ProgressLine(
    context: Context,
    private val fraction: Float,
    private val track: Int,
    private val fill: Int,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.color = track
        canvas.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, paint)
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            paint.color = fill
            canvas.drawRoundRect(0f, 0f, maxOf(h, w * f), h, h / 2, h / 2, paint)
        }
    }
}

/** 호흡에 맞춰 커졌다 작아지는 원 */
class BreathView(
    context: Context,
    private val startedAt: Long,
    private val circle: Int,
    private val ink: Int,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 20 * resources.displayMetrics.scaledDensity
    }
    private val next = Runnable { invalidate() }

    init {
        // 부드러움보다 배터리: 높은 주사율이 필요 없음
        if (Build.VERSION.SDK_INT >= 35) requestedFrameRate = 30f
    }

    override fun onDraw(canvas: Canvas) {
        val elapsed = SystemClock.elapsedRealtime() - startedAt
        val remaining = Logic.CRAVING_TIME - elapsed
        val breath = Logic.breath(elapsed)
        val cx = width / 2f
        val cy = height / 2f
        val max = min(cx, cy)
        paint.color = circle
        paint.alpha = 70
        canvas.drawCircle(cx, cy, max, paint)
        paint.alpha = 255
        val size = if (remaining > 0) breath.size else 1f
        canvas.drawCircle(cx, cy, max * (0.6f + 0.4f * size), paint)
        paint.color = ink
        val label = if (remaining > 0) breath.label else "수고했어요"
        canvas.drawText(label, cx, cy - (paint.ascent() + paint.descent()) / 2, paint)
        // 3분이 지나면 움직임을 멈춤
        removeCallbacks(next)
        if (remaining > 0) postDelayed(next, minOf(breath.redrawIn, remaining))
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) invalidate() else removeCallbacks(next)
    }
}

/** 최근 며칠 막대그래프: 왼쪽 = 참음, 오른쪽 = 피움 */
class ChartView(
    context: Context,
    private val days: List<DayStat>,
    private val resistColor: Int,
    private val smokeColor: Int,
    private val ink: Int,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 12 * resources.displayMetrics.scaledDensity
    }

    override fun onDraw(canvas: Canvas) {
        if (days.isEmpty()) return
        val d = resources.displayMetrics.density
        val textRoom = paint.textSize * 1.8f
        val area = height - textRoom * 2
        val base = textRoom + area
        val col = width.toFloat() / days.size
        val bar = col * 0.3f
        val top = maxOf(1, days.maxOf { maxOf(it.smoked, it.resisted) })

        days.forEachIndexed { i, stat ->
            val cx = col * i + col / 2
            fun draw(left: Float, count: Int, color: Int) {
                if (count == 0) return
                val y = base - area * count / top
                paint.color = color
                canvas.drawRoundRect(left, y, left + bar, base, 4 * d, 4 * d, paint)
                paint.color = ink
                canvas.drawText(count.toString(), left + bar / 2, y - 4 * d, paint)
            }
            draw(cx - bar - d, stat.resisted, resistColor)
            draw(cx + d, stat.smoked, smokeColor)
            paint.color = ink
            canvas.drawText("${stat.day.monthValue}/${stat.day.dayOfMonth}", cx, height - 4 * d, paint)
        }
    }
}
