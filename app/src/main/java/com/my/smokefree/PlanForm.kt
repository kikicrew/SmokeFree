package com.my.smokefree

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.LinearLayout
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val QUIT_LABEL = "바로 끊기"
private const val REDUCE_LABEL = "서서히 줄이기"

/** 처음 설정(first)과 설정 탭에서 함께 쓰는 금연 계획 입력 화면 */
fun MainActivity.planForm(first: Boolean) {
    val zone = ZoneId.systemDefault()
    val saved = store.plan
    var mode = saved.mode
    var startAt = saved.startAt
    var quitDay = saved.quitDay

    ui.header(content, if (first) "금연을 시작해요" else "설정")

    ui.section(content, "금연 방식")
    val modeCard = ui.card(content)
    val dates = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    fun pickDate(current: LocalDate, onPick: (LocalDate) -> Unit) {
        DatePickerDialog(
            this,
            { _, y, m, d -> onPick(LocalDate.of(y, m + 1, d)) },
            current.year, current.monthValue - 1, current.dayOfMonth,
        ).show()
    }

    fun drawDates() {
        dates.removeAllViews()
        val start = Instant.ofEpochMilli(startAt).atZone(zone)
        val day = DateTimeFormatter.ofPattern("yyyy년 M월 d일")
        if (mode == Mode.QUIT) {
            ui.text(dates, "정한 시각부터 한 개비도 피우지 않아요.", 14f, ui.inkSoft)
            ui.text(dates, "금연 시작", 13f, ui.inkSoft, 500).setPadding(0, ui.dp(12), 0, 0)
            ui.button(dates, start.format(DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm")), filled = false) {
                pickDate(start.toLocalDate()) { date ->
                    TimePickerDialog(this, { _, h, min ->
                        startAt = date.atTime(h, min).atZone(zone).toInstant().toEpochMilli()
                        drawDates()
                    }, start.hour, start.minute, false).show()
                }
            }
        } else {
            ui.text(dates, "하루 허용량이 매일 조금씩 줄어 목표일에 0이 돼요.", 14f, ui.inkSoft)
            ui.text(dates, "줄이기 시작", 13f, ui.inkSoft, 500).setPadding(0, ui.dp(12), 0, 0)
            ui.button(dates, start.format(day), filled = false) {
                pickDate(start.toLocalDate()) { date ->
                    val now = System.currentTimeMillis()
                    startAt = if (date == Logic.dateOf(now, zone)) now else Logic.startOfDay(date, zone)
                    drawDates()
                }
            }
            ui.text(dates, "완전히 끊는 날", 13f, ui.inkSoft, 500).setPadding(0, ui.dp(12), 0, 0)
            ui.button(dates, LocalDate.ofEpochDay(quitDay).format(day), filled = false) {
                pickDate(LocalDate.ofEpochDay(quitDay)) { date ->
                    quitDay = date.toEpochDay()
                    drawDates()
                }
            }
            val length = quitDay - start.toLocalDate().toEpochDay()
            if (length > 0) {
                ui.text(dates, "${length}일 동안 줄여요", 14f, ui.primary, 500).setPadding(0, ui.dp(8), 0, 0)
            }
        }
    }

    ui.chips(modeCard, listOf(QUIT_LABEL, REDUCE_LABEL), if (mode == Mode.QUIT) QUIT_LABEL else REDUCE_LABEL) {
        val picked = if (it == QUIT_LABEL) Mode.QUIT else Mode.REDUCE
        if (picked != mode) {
            mode = picked
            // 방식을 바꾸면 지금부터, 원래 방식으로 돌아오면 저장된 시각
            startAt = if (picked == saved.mode) saved.startAt else System.currentTimeMillis()
            drawDates()
        }
    }
    modeCard.addView(dates)
    dates.setPadding(0, ui.dp(16), 0, 0)
    drawDates()

    ui.section(content, "흡연 습관")
    val habit = ui.card(content)
    val perDay = ui.input(habit, "원래 하루에 피우던 개비 수", saved.perDay.toString(), number = true)
    val packPrice = ui.input(habit, "한 갑 가격 (원)", saved.packPrice.toString(), number = true)
    val perPack = ui.input(habit, "한 갑에 든 개비 수", saved.perPack.toString(), number = true)
    val period = ui.row(habit)
    fun periodInput(label: String, value: Int): EditText {
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        period.addView(column)
        ui.share(column, WRAP_CONTENT)
        return ui.input(column, label, if (value > 0) value.toString() else "", number = true)
    }
    val years = periodInput("흡연 기간 (년)", saved.smokedMonths / 12)
    val months = periodInput("(개월)", saved.smokedMonths % 12)
    ui.text(habit, "그동안 담배에 쓴 돈을 계산할 때 써요.", 12f, ui.inkSoft)
        .setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0)
    val reason = if (first) ui.input(habit, "금연하는 이유 (선택)", store.reason) else null

    ui.button(content, if (first) "시작하기" else "저장") {
        val count = perDay.text.toString().toIntOrNull()
        val price = packPrice.text.toString().toIntOrNull()
        val pack = perPack.text.toString().toIntOrNull()
        val startDay = Logic.dateOf(startAt, zone).toEpochDay()
        val y = years.text.toString().ifBlank { "0" }.toIntOrNull()
        val m = months.text.toString().ifBlank { "0" }.toIntOrNull()
        when {
            count == null || count !in 1..200 -> toast("하루 개비 수는 1~200으로 적어 주세요")
            price == null || price !in 0..100_000 -> toast("한 갑 가격을 확인해 주세요")
            pack == null || pack !in 1..100 -> toast("한 갑 개비 수는 1~100으로 적어 주세요")
            y == null || y !in 0..100 || m == null || m !in 0..1200 -> toast("흡연 기간을 확인해 주세요")
            mode == Mode.REDUCE && quitDay <= startDay -> toast("끊는 날은 시작일보다 뒤여야 해요")
            else -> {
                store.plan = Plan(mode, startAt, quitDay, count, price, pack, y * 12 + m)
                if (reason != null) store.reason = reason.text.toString().trim()
                toast("저장했어요")
                select(0)
            }
        }
    }

    if (first) return
    ui.section(content, "도움")
    ui.button(content, "금연상담전화 1544-9030", filled = false) { callQuitLine() }
    ui.button(content, "기록 모두 지우기", filled = false) {
        AlertDialog.Builder(this)
            .setTitle("기록을 모두 지울까요?")
            .setMessage("흡연·충동 기록이 모두 삭제되고 되돌릴 수 없어요.")
            .setPositiveButton("삭제") { _, _ ->
                store.clearEntries()
                toast("기록을 지웠어요")
            }
            .setNegativeButton("취소", null)
            .show()
    }
    ui.text(content, "모든 기록은 이 휴대폰 안에만 저장돼요.", 12f, ui.inkSoft)
        .setPadding(ui.dp(8), ui.dp(16), ui.dp(8), 0)
}
