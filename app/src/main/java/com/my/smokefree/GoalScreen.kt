package com.my.smokefree

import android.app.AlertDialog
import android.widget.LinearLayout
import java.time.ZoneId

/** 목표: 금연 이유, 아낀 돈으로 살 것, 배지 */
fun MainActivity.goalScreen() {
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val plan = store.plan
    val entries = store.entries
    val saved = Logic.saved(plan, entries, now)

    ui.header(content, "목표")

    ui.section(content, "내가 끊는 이유")
    val why = ui.card(content)
    val reason = store.reason
    if (reason.isEmpty()) ui.text(why, "이유를 적어 두면 담배 생각이 날 때 보여드려요.", 14f, ui.inkSoft)
    else ui.text(why, reason, 20f, ui.ink, 500)
    ui.button(why, "이유 적기", filled = false) { editReason() }

    ui.section(content, "아낀 돈으로")
    val goal = ui.card(content)
    val price = store.goalPrice
    if (price <= 0) {
        ui.text(goal, "하고 싶은 일이나 사고 싶은 것을 정해 보세요.", 14f, ui.inkSoft)
    } else {
        ui.text(goal, store.goalName, 22f, ui.ink, 700)
        ui.text(goal, "${Logic.won(saved)} / ${Logic.won(price)}", 15f, ui.inkSoft)
        ui.bar(goal, (saved.toDouble() / price).toFloat())
        val message = if (saved >= price) {
            "목표 금액을 모았어요! 나에게 선물하세요."
        } else {
            val days = Logic.daysToSave(plan, price - saved)
            "${Logic.won(price - saved)} 남았어요" + if (days != null) " · 약 ${days}일" else ""
        }
        ui.text(goal, message, 14f, ui.primary, 500).setPadding(0, ui.dp(12), 0, 0)
    }
    ui.button(goal, if (price <= 0) "목표 정하기" else "목표 바꾸기", filled = false) { editGoal() }

    val resisted = entries.count { it.kind == Kind.RESIST }
    val badges = Logic.badges(Logic.bestStreak(plan, entries, now, zone), resisted, saved)
    ui.section(content, "배지 ${badges.count { it.earned }} / ${badges.size}")
    badges.chunked(2).forEach { pair ->
        val line = ui.row(content)
        pair.forEach { badge ->
            val tile = ui.card(line, if (badge.earned) ui.container else ui.surface, 16)
            ui.share(tile)
            val color = if (badge.earned) ui.onContainer else ui.inkSoft
            ui.text(tile, (if (badge.earned) "★ " else "☆ ") + badge.title, 16f, color, 700)
            ui.text(tile, badge.desc, 12f, color)
        }
    }
}

private fun MainActivity.dialogForm(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(ui.dp(24), ui.dp(4), ui.dp(24), 0)
}

private fun MainActivity.editReason() {
    val form = dialogForm()
    val input = ui.input(form, "예: 가족에게 냄새 풍기지 않기", store.reason)
    AlertDialog.Builder(this)
        .setTitle("내가 끊는 이유")
        .setView(form)
        .setPositiveButton("저장") { _, _ ->
            store.reason = input.text.toString().trim()
            render()
        }
        .setNegativeButton("취소", null)
        .show()
}

private fun MainActivity.editGoal() {
    val form = dialogForm()
    val name = ui.input(form, "무엇을 하고 싶나요?", store.goalName)
    val price = ui.input(
        form, "필요한 금액 (원)",
        if (store.goalPrice > 0) store.goalPrice.toString() else "", number = true,
    )
    AlertDialog.Builder(this)
        .setTitle("목표 정하기")
        .setView(form)
        .setPositiveButton("저장") { _, _ ->
            val amount = price.text.toString().toLongOrNull() ?: 0L
            if (name.text.isBlank() || amount <= 0) {
                toast("이름과 금액을 모두 적어 주세요")
            } else {
                store.goalName = name.text.toString().trim()
                store.goalPrice = amount
                render()
            }
        }
        .setNegativeButton("취소", null)
        .show()
}
