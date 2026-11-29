package com.my.smokefree

import android.app.AlertDialog
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 기록: 흡연·충동 기록과 패턴 분석 */
fun MainActivity.recordScreen() {
    val zone = ZoneId.systemDefault()
    val entries = store.entries
    val today = Logic.dateOf(System.currentTimeMillis(), zone)

    ui.header(content, "기록")
    val actions = ui.row(content)
    ui.share(ui.button(actions, "참았어요") { record(Kind.RESIST) }, WRAP_CONTENT)
    ui.share(ui.button(actions, "피웠어요", filled = false) { record(Kind.SMOKE) }, WRAP_CONTENT)

    ui.section(content, "최근 7일")
    val chartCard = ui.card(content)
    chartCard.addView(
        ChartView(this, Logic.recentDays(entries, today, 7, zone), ui.primary, ui.error, ui.inkSoft),
        LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(160)),
    )
    val legend = ui.row(chartCard)
    ui.share(ui.text(legend, "● 참음", 13f, ui.primary, 700), WRAP_CONTENT)
    ui.share(ui.text(legend, "● 피움", 13f, ui.error, 700), WRAP_CONTENT)

    ui.section(content, "나의 패턴")
    val pattern = ui.card(content)
    if (entries.isEmpty()) {
        ui.text(pattern, "기록이 쌓이면 언제 담배 생각이 나는지 알려드려요.", 14f, ui.inkSoft)
    } else {
        ui.text(pattern, "자주 생각나는 상황", 13f, ui.inkSoft, 500)
        Logic.topTriggers(entries).forEachIndexed { i, (name, count) ->
            ui.text(pattern, "${i + 1}. $name  ·  ${count}번", 17f, ui.ink, 500)
                .setPadding(0, ui.dp(4), 0, 0)
        }
        Logic.peakHour(entries, zone)?.let { hour ->
            ui.text(pattern, "가장 조심할 시간", 13f, ui.inkSoft, 500).setPadding(0, ui.dp(16), 0, 0)
            ui.text(pattern, "${Logic.hourLabel(hour)}대", 17f, ui.ink, 500)
        }
    }

    if (entries.isEmpty()) return
    ui.section(content, "지난 기록 (누르면 삭제)")
    val format = DateTimeFormatter.ofPattern("M월 d일 HH:mm")
    entries.sortedByDescending { it.at }.take(30).forEach { entry ->
        val time = Instant.ofEpochMilli(entry.at).atZone(zone).format(format)
        val smoked = entry.kind == Kind.SMOKE
        val item = ui.card(content, padding = 16)
        item.background = ui.pressable(ui.surface, 20)
        ui.text(item, "${if (smoked) "피움" else "참음"}  ·  ${entry.trigger}", 16f, if (smoked) ui.error else ui.primary, 700)
        ui.text(item, time, 13f, ui.inkSoft)
        item.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("이 기록을 지울까요?")
                .setMessage("$time · ${entry.trigger}")
                .setPositiveButton("삭제") { _, _ ->
                    store.remove(entry)
                    render()
                }
                .setNegativeButton("취소", null)
                .show()
        }
    }
}
