package com.my.smokefree

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** 아래 탭 4개(홈·기록·목표·설정)를 가진 첫 화면 */
class MainActivity : Activity() {

    lateinit var ui: Ui
    lateinit var store: Store
    lateinit var content: LinearLayout

    /** 홈의 시계 갱신. 다음에 다시 부를 때까지의 시간(ms)을 돌려줌 */
    var tick: (() -> Long)? = null

    private lateinit var scroll: ScrollView
    private lateinit var nav: LinearLayout
    private var tab = 0
    private var keyboardUp = false

    private val handler = Handler(Looper.getMainLooper())
    private val ticker: Runnable = Runnable { runTick() }

    /** 바꿀 것이 있는 화면에서만, 바뀔 때가 되면 깨어남 */
    private fun runTick() {
        val wait = tick?.invoke() ?: return
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, wait)
    }

    private fun restartTick() {
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private val tabs = listOf(
        R.drawable.ic_home to "홈",
        R.drawable.ic_chart to "기록",
        R.drawable.ic_flag to "목표",
        R.drawable.ic_tune to "설정",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        ui = Ui(this)
        store = Store(this)
        tab = savedInstanceState?.getInt("tab") ?: 0

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(32))
        }
        scroll = ScrollView(this).apply { addView(content) }
        nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(ui.surface)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ui.bg)
            addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(nav, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            val ime = insets.getInsets(WindowInsets.Type.ime())
            keyboardUp = ime.bottom > 0
            v.setPadding(bars.left, bars.top, bars.right, if (keyboardUp) ime.bottom else 0)
            nav.setPadding(0, ui.dp(10), 0, bars.bottom + ui.dp(10))
            showNav()
            insets
        }
        setContentView(root)
        ui.systemBars(ui.surface)
    }

    override fun onResume() {
        super.onResume()
        // 입력 중인 설정 화면은 다시 그리지 않음
        val editing = !store.ready || tab == 3
        if (content.childCount == 0 || !editing) render()
        restartTick()
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
    }

    fun render() {
        tick = null
        content.removeAllViews()
        if (!store.ready) {
            planForm(first = true)
        } else {
            when (tab) {
                0 -> homeScreen()
                1 -> recordScreen()
                2 -> goalScreen()
                else -> planForm(first = false)
            }
        }
        drawNav()
        restartTick()
    }

    fun select(index: Int) {
        tab = index
        render()
        scroll.scrollTo(0, 0)
    }

    private fun showNav() {
        nav.visibility = if (store.ready && !keyboardUp) View.VISIBLE else View.GONE
    }

    private fun drawNav() {
        nav.removeAllViews()
        tabs.forEachIndexed { i, (icon, label) ->
            val on = i == tab
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener { select(i) }
                contentDescription = label
            }
            val image = ImageView(this).apply {
                setImageResource(icon)
                imageTintList = ColorStateList.valueOf(if (on) ui.onContainer else ui.inkSoft)
                setPadding(ui.dp(20), ui.dp(4), ui.dp(20), ui.dp(4))
                if (on) background = ui.rounded(ui.container, 16)
            }
            item.addView(image, LinearLayout.LayoutParams(ui.dp(64), ui.dp(32)))
            item.addView(TextView(this).apply {
                text = label
                textSize = 12f
                typeface = ui.font(if (on) 700 else 500)
                setTextColor(if (on) ui.ink else ui.inkSoft)
                setPadding(0, ui.dp(4), 0, 0)
            }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            nav.addView(item, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        showNav()
    }

    // ---------- 여러 화면이 함께 쓰는 동작 ----------

    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    fun openCraving() = startActivity(Intent(this, CravingActivity::class.java))

    /** 상황을 고른 뒤 기록 */
    fun record(kind: Kind) {
        val title = if (kind == Kind.SMOKE) "어떤 상황에서 피웠나요?" else "어떤 상황에서 참았나요?"
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(Logic.TRIGGERS.toTypedArray()) { _, i ->
                store.add(kind, Logic.TRIGGERS[i])
                toast(if (kind == Kind.SMOKE) "기록했어요. 다시 해보면 돼요" else "잘 참았어요!")
                render()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    /** 국립암센터 금연상담전화 (전화 앱만 열고, 걸지는 않음) */
    fun callQuitLine() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:15449030")))
        } catch (_: ActivityNotFoundException) {
            toast("금연상담전화 1544-9030")
        }
    }
}
