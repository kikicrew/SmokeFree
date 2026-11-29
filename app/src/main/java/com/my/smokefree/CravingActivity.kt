package com.my.smokefree

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/** 충동 대처: 3분 타이머, 호흡 안내, 할 일 제안, 금연 이유 */
class CravingActivity : Activity() {

    private val tips = listOf(
        "찬물 한 잔을 천천히 마셔 보세요",
        "자리에서 일어나 잠깐 걸어 보세요",
        "양치를 하거나 껌을 씹어 보세요",
        "손에 펜이나 컵을 쥐어 보세요",
        "담배 생각은 몇 분이면 지나가요",
        "창문을 열고 바람을 쐬어 보세요",
        "믿는 사람에게 메시지를 보내 보세요",
    )

    private var startedAt = 0L
    private var trigger = Logic.TRIGGERS.last()
    private lateinit var timer: TextView
    private lateinit var tip: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            val left = (Logic.CRAVING_TIME - elapsed + 999) / 1000
            val next = tips[((elapsed / 20_000) % tips.size).toInt()]
            if (tip.text.toString() != next) tip.text = next
            if (left <= 0) {
                // 끝나면 더 깨어나지 않고, 화면도 평소처럼 꺼지게 함
                timer.text = "3분 버텼어요!"
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                return
            }
            timer.text = String.format(Locale.US, "%d:%02d", left / 60, left % 60)
            handler.postDelayed(this, 1000 - elapsed % 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        startedAt = savedInstanceState?.getLong("startedAt") ?: SystemClock.elapsedRealtime()
        trigger = savedInstanceState?.getString("trigger") ?: trigger

        val ui = Ui(this)
        val store = Store(this)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(24))
        }

        ui.text(column, "3분만 버텨요", 18f, ui.inkSoft, 500).apply {
            gravity = Gravity.CENTER
            setPadding(0, ui.dp(32), 0, 0)
        }
        timer = ui.text(column, "", 48f, ui.ink, 500).apply { gravity = Gravity.CENTER }
        column.addView(
            BreathView(this, startedAt, ui.container, ui.onContainer),
            LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(220)).apply { topMargin = ui.dp(16) },
        )
        tip = ui.text(column, "", 17f, ui.primary, 500).apply {
            gravity = Gravity.CENTER
            setPadding(ui.dp(8), ui.dp(20), ui.dp(8), ui.dp(12))
        }

        if (store.reason.isNotEmpty()) {
            val why = ui.card(column)
            ui.text(why, "내가 끊는 이유", 13f, ui.inkSoft, 500)
            ui.text(why, store.reason, 20f, ui.ink, 700)
        }

        ui.section(column, "지금 어떤 상황인가요?")
        ui.chips(column, Logic.TRIGGERS, trigger) { trigger = it }

        ui.button(column, "참아냈어요") {
            store.add(Kind.RESIST, trigger)
            val wins = store.entries.count { it.kind == Kind.RESIST }
            done("잘했어요! 지금까지 ${wins}번 이겨냈어요")
        }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = ui.dp(24) }
        ui.button(column, "결국 피웠어요", filled = false) {
            store.add(Kind.SMOKE, trigger)
            done("괜찮아요. 지금부터 다시 시작하면 돼요")
        }

        val scroll = ScrollView(this).apply {
            setBackgroundColor(ui.bg)
            addView(column)
        }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(scroll)
        ui.systemBars(ui.bg)
    }

    private fun done(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onResume() {
        super.onResume()
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong("startedAt", startedAt)
        outState.putString("trigger", trigger)
    }
}
