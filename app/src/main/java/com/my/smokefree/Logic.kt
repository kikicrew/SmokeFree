package com.my.smokefree

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.ceil

/** QUIT = 바로 끊기, REDUCE = 서서히 줄이기 */
enum class Mode { QUIT, REDUCE }

/** SMOKE = 피움, RESIST = 충동을 참음 */
enum class Kind { SMOKE, RESIST }

data class Entry(val at: Long, val kind: Kind, val trigger: String)

data class Plan(
    val mode: Mode,
    /** 바로 끊기: 금연 시작 시각 / 줄이기: 줄이기 시작 시각 */
    val startAt: Long,
    /** 줄이기: 완전히 끊는 날 (epochDay). 바로 끊기에서는 쓰지 않음 */
    val quitDay: Long,
    /** 원래 하루에 피우던 개비 수 */
    val perDay: Int,
    val packPrice: Int,
    val perPack: Int,
    /** 지금까지 담배를 피운 기간 (개월). 0 = 입력 안 함 */
    val smokedMonths: Int = 0,
)

data class DayStat(val day: LocalDate, val smoked: Int, val resisted: Int)
data class Milestone(val after: Long, val label: String, val effect: String)
data class Badge(val title: String, val desc: String, val earned: Boolean)
/** redrawIn: 다음에 다시 그려야 할 때까지의 시간(ms) */
data class Breath(val label: String, val size: Float, val redrawIn: Long)

/** 안드로이드에 의존하지 않는 계산 전부 (단위 테스트 대상) */
object Logic {
    const val MINUTE = 60_000L
    const val HOUR = 60 * MINUTE
    const val DAY = 24 * HOUR
    const val CRAVING_TIME = 3 * MINUTE
    /** 움직이는 그림의 다시 그리기 간격 (초당 약 30번) */
    const val FRAME = 33L
    private const val DAYS_PER_MONTH = 365.25 / 12

    val TRIGGERS = listOf("식후", "커피", "스트레스", "술자리", "심심함", "아침 기상", "일·공부", "기타")

    /** 금연 후 몸의 변화 (WHO 자료의 일반적인 평균) */
    val MILESTONES = listOf(
        Milestone(20 * MINUTE, "20분", "심장 박동과 혈압이 내려가요"),
        Milestone(12 * HOUR, "12시간", "혈액 속 일산화탄소가 정상 수준이 돼요"),
        Milestone(14 * DAY, "2주", "혈액순환과 폐 기능이 좋아지기 시작해요"),
        Milestone(30 * DAY, "1개월", "기침과 숨 가쁨이 줄어들기 시작해요"),
        Milestone(365 * DAY, "1년", "심장병 위험이 흡연자의 절반 수준이 돼요"),
        Milestone(5 * 365 * DAY, "5년", "뇌졸중 위험이 비흡연자에 가까워지기 시작해요"),
        Milestone(10 * 365 * DAY, "10년", "폐암 사망 위험이 흡연자의 절반 수준이 돼요"),
        Milestone(15 * 365 * DAY, "15년", "심장병 위험이 비흡연자 수준이 돼요"),
    )

    fun dateOf(at: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    fun startOfDay(day: LocalDate, zone: ZoneId): Long =
        day.atStartOfDay(zone).toInstant().toEpochMilli()

    /** 담배를 완전히 끊는 시각 */
    fun quitAt(plan: Plan, zone: ZoneId): Long = when (plan.mode) {
        Mode.QUIT -> plan.startAt
        Mode.REDUCE -> maxOf(plan.startAt, startOfDay(LocalDate.ofEpochDay(plan.quitDay), zone))
    }

    /** 줄이기 계획의 하루 허용량. 시작일은 평소만큼, 매일 고르게 줄어 목표일에 0 */
    fun allowance(plan: Plan, day: LocalDate, zone: ZoneId): Int {
        val start = dateOf(plan.startAt, zone).toEpochDay()
        val total = plan.quitDay - start
        val passed = day.toEpochDay() - start
        if (total <= 0 || passed >= total) return 0
        if (passed <= 0) return plan.perDay
        return ((plan.perDay * (total - passed) + total - 1) / total).toInt()
    }

    private fun smokeTimes(entries: List<Entry>, from: Long, to: Long): List<Long> =
        entries.filter { it.kind == Kind.SMOKE && it.at in from..to }.map { it.at }.sorted()

    /** 지금까지 이어진 무흡연 시간. 다시 피우면 그때부터 새로 셈 */
    fun smokeFree(plan: Plan, entries: List<Entry>, now: Long, zone: ZoneId): Long {
        val quit = quitAt(plan, zone)
        if (now < quit) return 0
        return now - (smokeTimes(entries, quit, now).lastOrNull() ?: quit)
    }

    /** 가장 길었던 무흡연 시간 (배지는 한 번 얻으면 유지) */
    fun bestStreak(plan: Plan, entries: List<Entry>, now: Long, zone: ZoneId): Long {
        val quit = quitAt(plan, zone)
        if (now < quit) return 0
        val points = listOf(quit) + smokeTimes(entries, quit, now) + now
        return points.zipWithNext { a, b -> b - a }.maxOrNull() ?: 0
    }

    /** 원래대로 피웠을 때보다 덜 피운 개비 수 */
    fun avoided(plan: Plan, entries: List<Entry>, now: Long): Long {
        if (now <= plan.startAt) return 0
        val usual = plan.perDay * ((now - plan.startAt).toDouble() / DAY)
        val actual = smokeTimes(entries, plan.startAt, now).size
        return (usual - actual).toLong().coerceAtLeast(0)
    }

    fun saved(plan: Plan, entries: List<Entry>, now: Long): Long =
        avoided(plan, entries, now) * plan.packPrice / plan.perPack.coerceAtLeast(1)

    /** 앱을 쓰기 전에 담배에 쓴 돈 (흡연 기간 × 하루 개비 수, 지금 가격으로 추정) */
    fun spentBefore(plan: Plan): Long =
        (plan.perDay * (plan.smokedMonths * DAYS_PER_MONTH) * plan.packPrice /
            plan.perPack.coerceAtLeast(1)).toLong()

    /** 앱에 '피움'으로 기록한 담배 값 */
    fun spentLogged(plan: Plan, entries: List<Entry>): Long =
        entries.count { it.kind == Kind.SMOKE }.toLong() * plan.packPrice / plan.perPack.coerceAtLeast(1)

    /** 남은 금액을 모으는 데 걸리는 날 수. 계산할 수 없으면 null */
    fun daysToSave(plan: Plan, remaining: Long): Long? {
        val daily = plan.perDay.toDouble() * plan.packPrice / plan.perPack.coerceAtLeast(1)
        if (daily <= 0) return null
        return ceil(remaining.coerceAtLeast(0) / daily).toLong()
    }

    fun countOn(entries: List<Entry>, day: LocalDate, kind: Kind, zone: ZoneId): Int =
        entries.count { it.kind == kind && dateOf(it.at, zone) == day }

    fun recentDays(entries: List<Entry>, today: LocalDate, n: Int, zone: ZoneId): List<DayStat> =
        (n - 1 downTo 0).map { back ->
            val day = today.minusDays(back.toLong())
            DayStat(
                day,
                countOn(entries, day, Kind.SMOKE, zone),
                countOn(entries, day, Kind.RESIST, zone),
            )
        }

    /** 담배 생각이 자주 난 상황 */
    fun topTriggers(entries: List<Entry>, n: Int = 3): List<Pair<String, Int>> =
        entries.groupingBy { it.trigger }.eachCount()
            .toList().sortedByDescending { it.second }.take(n)

    /** 담배 생각이 가장 자주 난 시(0~23) */
    fun peakHour(entries: List<Entry>, zone: ZoneId): Int? =
        entries.groupingBy { Instant.ofEpochMilli(it.at).atZone(zone).hour }.eachCount()
            .maxByOrNull { it.value }?.key

    fun hourLabel(hour: Int): String {
        val half = if (hour < 12) "오전" else "오후"
        val h = if (hour % 12 == 0) 12 else hour % 12
        return "$half ${h}시"
    }

    fun badges(best: Long, resisted: Int, saved: Long): List<Badge> {
        val time = listOf(
            "첫 하루" to 1, "3일 고비" to 3, "일주일" to 7, "2주" to 14,
            "한 달" to 30, "100일" to 100, "반년" to 180, "1년" to 365,
        ).map { (title, days) -> Badge(title, "${days}일 연속 금연", best >= days * DAY) }
        val wins = listOf("첫 승리" to 1, "충동 사냥꾼" to 10, "흔들림 없음" to 50)
            .map { (title, n) -> Badge(title, "충동 ${n}번 이겨내기", resisted >= n) }
        val money = listOf("첫 만 원" to 10_000L, "5만 원" to 50_000L, "20만 원" to 200_000L)
            .map { (title, amount) -> Badge(title, "${won(amount)} 아끼기", saved >= amount) }
        return time + wins + money
    }

    /** 호흡 안내: 4초 들이쉬고, 4초 멈추고, 6초 내쉼. size 는 원 크기 0~1 */
    fun breath(elapsed: Long): Breath {
        val t = elapsed.coerceAtLeast(0) % 14_000
        return when {
            t < 4_000 -> Breath("들이쉬세요", t / 4_000f, FRAME)
            // 멈춰 있는 동안은 그림이 안 변하므로 끝날 때까지 쉼
            t < 8_000 -> Breath("잠시 멈춤", 1f, 8_000 - t)
            else -> Breath("내쉬세요", 1f - (t - 8_000) / 6_000f, FRAME)
        }
    }

    /** 분 단위 표시 (화면을 1분에 한 번만 바꾸면 됨) */
    fun duration(ms: Long): String {
        val total = ms.coerceAtLeast(0) / MINUTE
        val days = total / 1440
        val hours = total % 1440 / 60
        val minutes = total % 60
        return when {
            days > 0 -> "${days}일 ${hours}시간 ${minutes}분"
            hours > 0 -> "${hours}시간 ${minutes}분"
            else -> "${minutes}분"
        }
    }

    fun won(v: Long): String = String.format(Locale.KOREA, "%,d원", v)

    // ---------- 기록 저장 형식: 한 줄에 "시각|종류|상황" ----------

    fun encode(entries: List<Entry>): String =
        entries.joinToString("\n") { "${it.at}|${it.kind.name}|${it.trigger}" }

    fun decode(text: String): List<Entry> = text.lines().mapNotNull { line ->
        val parts = line.split('|', limit = 3)
        if (parts.size != 3) return@mapNotNull null
        val at = parts[0].toLongOrNull() ?: return@mapNotNull null
        val kind = Kind.values().firstOrNull { it.name == parts[1] } ?: return@mapNotNull null
        Entry(at, kind, parts[2])
    }
}
