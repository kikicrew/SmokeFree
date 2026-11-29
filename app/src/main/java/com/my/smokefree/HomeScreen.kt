package com.my.smokefree

import java.time.ZoneId

/** 홈: 금연 현황판 + 충동 대처 버튼 */
fun MainActivity.homeScreen() {
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val today = Logic.dateOf(now, zone)
    val plan = store.plan
    val entries = store.entries
    val quit = Logic.quitAt(plan, zone)
    val quitting = now >= quit
    val reducing = !quitting && plan.mode == Mode.REDUCE

    ui.header(content, "금연 도우미")
    val hero = ui.card(content, ui.container, 24)

    when {
        quitting -> {
            ui.text(hero, "담배 없이 지낸 시간", 15f, ui.onContainer, 500)
            val clock = ui.text(hero, Logic.duration(Logic.smokeFree(plan, entries, now, zone)), 36f, ui.onContainer, 500)
            tick = {
                val free = Logic.smokeFree(plan, entries, System.currentTimeMillis(), zone)
                clock.text = Logic.duration(free)
                Logic.MINUTE - free % Logic.MINUTE
            }
        }

        reducing -> {
            val allowed = Logic.allowance(plan, today, zone)
            val smoked = Logic.countOn(entries, today, Kind.SMOKE, zone)
            val over = smoked > allowed
            ui.text(hero, if (over) "오늘 허용량을 넘었어요" else "오늘 남은 담배", 15f, ui.onContainer, 500)
            ui.text(
                hero,
                if (over) "${smoked - allowed}개비 초과" else "${allowed - smoked}개비",
                40f, if (over) ui.error else ui.onContainer, 500,
            )
            ui.text(hero, "허용 ${allowed}개비 중 ${smoked}개비 피움", 14f, ui.onContainer)
            ui.bar(
                hero,
                if (allowed == 0) 1f else smoked.toFloat() / allowed,
                ui.surface,
                if (over) ui.error else ui.primary,
            )
            val left = plan.quitDay - today.toEpochDay()
            ui.text(hero, "완전히 끊는 날까지 D-$left", 14f, ui.onContainer, 500)
                .setPadding(0, ui.dp(12), 0, 0)
            // 날짜가 바뀌거나 금연일이 되면 새로 그림
            tick = {
                val t = System.currentTimeMillis()
                if (t >= quit || Logic.dateOf(t, zone) != today) render()
                Logic.MINUTE - t % Logic.MINUTE
            }
        }

        else -> {
            ui.text(hero, "금연 시작까지", 15f, ui.onContainer, 500)
            val clock = ui.text(hero, Logic.duration(quit - now), 36f, ui.onContainer, 500)
            tick = {
                val t = System.currentTimeMillis()
                clock.text = Logic.duration(quit - t)
                if (t >= quit) render()
                (quit - t).coerceAtLeast(0) % Logic.MINUTE + 1
            }
        }
    }

    val stats = ui.row(content)
    listOf(
        "아낀 돈" to Logic.won(Logic.saved(plan, entries, now)),
        "덜 피운 담배" to "${Logic.avoided(plan, entries, now)}개비",
        "이겨낸 충동" to "${entries.count { it.kind == Kind.RESIST }}번",
    ).forEach { (label, value) ->
        val tile = ui.card(stats, padding = 14)
        ui.share(tile)
        ui.text(tile, label, 12f, ui.inkSoft, 500)
        ui.text(tile, value, 18f, ui.ink, 700)
    }

    ui.button(content, "담배 생각이 나요") { openCraving() }.apply {
        minHeight = ui.dp(72)
        textSize = 20f
    }
    if (reducing) ui.button(content, "한 개비 피웠어요", filled = false) { record(Kind.SMOKE) }

    val before = Logic.spentBefore(plan)
    val logged = Logic.spentLogged(plan, entries)
    val smokedCount = entries.count { it.kind == Kind.SMOKE }
    ui.section(content, "지금까지 담배에 쓴 돈")
    val spent = ui.card(content)
    ui.text(spent, Logic.won(before + logged), 30f, ui.ink, 700)
    if (plan.smokedMonths > 0) {
        val period = listOf(plan.smokedMonths / 12 to "년", plan.smokedMonths % 12 to "개월")
            .filter { it.first > 0 }
            .joinToString(" ") { "${it.first}${it.second}" }
        ui.text(spent, "그동안 ${period}: 약 ${Logic.won(before)}", 14f, ui.inkSoft)
    }
    ui.text(spent, "앱에 기록한 ${smokedCount}개비: ${Logic.won(logged)}", 14f, ui.inkSoft)
    if (plan.smokedMonths > 0) {
        ui.text(spent, "지금 담뱃값과 흡연량으로 계산한 추정치예요.", 12f, ui.inkSoft)
            .setPadding(0, ui.dp(8), 0, 0)
    } else {
        ui.button(spent, "흡연 기간 입력하기", filled = false) { select(3) }
    }

    if (quitting) {
        val free = Logic.smokeFree(plan, entries, now, zone)
        val next = Logic.MILESTONES.firstOrNull { free < it.after }
        ui.section(content, "몸의 회복")
        val health = ui.card(content)
        Logic.MILESTONES.forEach { m ->
            val done = free >= m.after
            val color = if (done) ui.primary else if (m == next) ui.ink else ui.inkSoft
            ui.text(health, (if (done) "✓ " else "") + m.label, 14f, color, 700)
                .setPadding(0, ui.dp(8), 0, 0)
            ui.text(health, m.effect, 14f, if (done || m == next) ui.ink else ui.inkSoft)
            if (m == next) ui.bar(health, (free.toDouble() / m.after).toFloat())
        }
        ui.text(health, "WHO 자료의 일반적인 평균이며 사람마다 달라요.", 12f, ui.inkSoft)
            .setPadding(0, ui.dp(16), 0, 0)
    }

    ui.button(content, "금연상담전화 1544-9030", filled = false) { callQuitLine() }
}
