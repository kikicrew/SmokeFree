package com.my.smokefree

import android.app.Activity
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsetsController
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** 구글 픽셀(Material You) 느낌의 색·글꼴·부품 */
class Ui(private val activity: Activity) {

    private val density = activity.resources.displayMetrics.density
    fun dp(v: Int) = (v * density).toInt()

    val dark = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

    /** 바탕화면에서 뽑은 시스템 색 (Android 12+), 없으면 기본 색 */
    private fun pick(light: Int, night: Int, fallbackLight: String, fallbackNight: String): Int =
        if (Build.VERSION.SDK_INT >= 31) activity.getColor(if (dark) night else light)
        else Color.parseColor(if (dark) fallbackNight else fallbackLight)

    val bg = pick(android.R.color.system_neutral1_50, android.R.color.system_neutral1_900, "#F8F9FF", "#111318")
    val surface = pick(android.R.color.system_neutral1_10, android.R.color.system_neutral1_800, "#FFFFFF", "#1E2025")
    val ink = pick(android.R.color.system_neutral1_900, android.R.color.system_neutral1_100, "#1A1C1E", "#E2E2E6")
    val inkSoft = pick(android.R.color.system_neutral2_700, android.R.color.system_neutral2_200, "#44474E", "#C4C6D0")
    val primary = pick(android.R.color.system_accent1_600, android.R.color.system_accent1_200, "#3A5BA9", "#A8C7FA")
    val onPrimary = pick(android.R.color.system_accent1_0, android.R.color.system_accent1_800, "#FFFFFF", "#062E6F")
    val container = pick(android.R.color.system_accent1_100, android.R.color.system_accent1_700, "#D8E2FF", "#284777")
    val onContainer = pick(android.R.color.system_accent1_900, android.R.color.system_accent1_100, "#001A41", "#D8E2FF")
    val field = pick(android.R.color.system_neutral2_100, android.R.color.system_neutral2_700, "#E1E2EC", "#44474E")
    val error = Color.parseColor(if (dark) "#F2B8B5" else "#B3261E")

    private val sans = Typeface.create("google-sans", Typeface.NORMAL)
    fun font(weight: Int): Typeface = Typeface.create(sans, weight, false)

    /** 상태바·내비게이션바 아이콘 색 맞추기 (setContentView 뒤에 호출) */
    @Suppress("DEPRECATION")
    fun systemBars(bottom: Int) {
        activity.window.statusBarColor = bg
        activity.window.navigationBarColor = bottom
        val flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        activity.window.insetsController?.setSystemBarsAppearance(if (dark) 0 else flags, flags)
    }

    fun rounded(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    fun pressable(color: Int, radius: Int): Drawable =
        RippleDrawable(ColorStateList.valueOf(0x33888888), rounded(color, radius), rounded(Color.WHITE, radius))

    fun text(parent: LinearLayout, s: CharSequence, size: Float = 15f, color: Int = ink, weight: Int = 400): TextView {
        val v = TextView(activity)
        v.text = s
        v.textSize = size
        v.typeface = font(weight)
        v.setTextColor(color)
        parent.addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return v
    }

    /** 화면 큰 제목 */
    fun header(parent: LinearLayout, s: String) {
        text(parent, s, 32f).setPadding(dp(8), dp(32), dp(8), dp(12))
    }

    /** 묶음 이름 */
    fun section(parent: LinearLayout, s: String) {
        text(parent, s, 14f, primary, 500).setPadding(dp(8), dp(20), dp(8), dp(4))
    }

    /** 둥근 타일 */
    fun card(parent: LinearLayout, color: Int = surface, padding: Int = 20): LinearLayout {
        val v = LinearLayout(activity)
        v.orientation = LinearLayout.VERTICAL
        v.background = rounded(color, 24)
        v.setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
        parent.addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        return v
    }

    fun row(parent: LinearLayout): LinearLayout {
        val v = LinearLayout(activity)
        v.orientation = LinearLayout.HORIZONTAL
        parent.addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        return v
    }

    /** 가로 줄 안에서 같은 너비로 나누기 */
    fun share(v: View, height: Int = MATCH_PARENT) {
        val first = (v.parent as LinearLayout).indexOfChild(v) == 0
        v.layoutParams = LinearLayout.LayoutParams(0, height, 1f).apply {
            marginStart = if (first) 0 else dp(8)
        }
    }

    fun button(parent: LinearLayout, label: String, filled: Boolean = true, onClick: () -> Unit): TextView {
        val v = text(parent, label, 16f, if (filled) onPrimary else onContainer, 500)
        v.gravity = Gravity.CENTER
        v.minHeight = dp(52)
        v.setPadding(dp(16), dp(8), dp(16), dp(8))
        v.background = pressable(if (filled) primary else container, 28)
        v.setOnClickListener { onClick() }
        (v.layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        return v
    }

    fun bar(parent: LinearLayout, fraction: Float, track: Int = field, fill: Int = primary) {
        parent.addView(
            ProgressLine(activity, fraction, track, fill),
            LinearLayout.LayoutParams(MATCH_PARENT, dp(10)).apply { topMargin = dp(12) },
        )
    }

    /** 하나만 고르는 칩 목록 */
    fun chips(parent: LinearLayout, labels: List<String>, selected: String?, onPick: (String) -> Unit) {
        val flow = FlowLayout(activity, dp(8))
        parent.addView(flow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        val views = mutableListOf<TextView>()
        fun style(chosen: String?) {
            views.forEach {
                val on = it.text.toString() == chosen
                it.background = pressable(if (on) primary else field, 20)
                it.setTextColor(if (on) onPrimary else ink)
            }
        }
        labels.forEach { label ->
            val v = TextView(activity)
            v.text = label
            v.textSize = 15f
            v.typeface = font(500)
            v.setPadding(dp(18), dp(10), dp(18), dp(10))
            v.setOnClickListener {
                style(label)
                onPick(label)
            }
            views.add(v)
            flow.addView(v)
        }
        style(selected)
    }

    fun input(parent: LinearLayout, label: String, value: String, number: Boolean = false): EditText {
        text(parent, label, 13f, inkSoft, 500).setPadding(dp(4), dp(12), dp(4), dp(4))
        val v = EditText(activity)
        v.setText(value)
        v.textSize = 17f
        v.typeface = font(400)
        v.setTextColor(ink)
        v.isSingleLine = true
        v.inputType = if (number) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
        v.background = rounded(field, 16)
        v.setPadding(dp(16), dp(12), dp(16), dp(12))
        parent.addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return v
    }
}
