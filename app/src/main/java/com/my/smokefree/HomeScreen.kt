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
            val clock = ui.text(hero, Logic.duration(Logic.smokeFree(plan, entries, now, zone)), 40f, ui.onContainer, 500)
            tick = {
                clock.text = Logic.duration(Logic.smokeFree(plan, entries, System.currentTimeMillis(), zone))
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
            }
        }

        else -> {
            ui.text(hero, "금연 시작까지", 15f, ui.onContainer, 500)
            val clock = ui.text(hero, Logic.duration(quit - now), 40f, ui.onContainer, 500)
            tick = {
                val t = System.currentTimeMillis()
                clock.text = Logic.duration(quit - t)
                if (t >= quit) render()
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
