package com.my.smokefree

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LogicTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val first = LocalDate.of(2026, 12, 1)
    private val start = Logic.startOfDay(first, zone)

    private fun plan(mode: Mode = Mode.QUIT, perDay: Int = 20, days: Long = 10) =
        Plan(mode, start, first.toEpochDay() + days, perDay, 4500, 20)

    private fun smoke(at: Long) = Entry(at, Kind.SMOKE, "커피")

    @Test
    fun allowanceFallsEvenlyToZero() {
        val p = plan(Mode.REDUCE, perDay = 10)
        fun on(day: Long) = Logic.allowance(p, first.plusDays(day), zone)
        assertEquals(10, on(-1))
        assertEquals(10, on(0))
        assertEquals(9, on(1))
        assertEquals(5, on(5))
        assertEquals(1, on(9))
        assertEquals(0, on(10))
        assertEquals(0, on(30))
    }

    @Test
    fun allowanceStaysAtLeastOneUntilQuitDay() {
        val p = plan(Mode.REDUCE, perDay = 5, days = 28)
        assertEquals(1, Logic.allowance(p, first.plusDays(27), zone))
        assertEquals(0, Logic.allowance(p, first.plusDays(28), zone))
    }

    @Test
    fun quitTimeDependsOnMode() {
        assertEquals(start, Logic.quitAt(plan(Mode.QUIT), zone))
        assertEquals(start + 10 * Logic.DAY, Logic.quitAt(plan(Mode.REDUCE), zone))
    }

    @Test
    fun smokeFreeRestartsAfterRelapse() {
        val entries = listOf(smoke(start + 2 * Logic.DAY))
        val now = start + 5 * Logic.DAY
        assertEquals(3 * Logic.DAY, Logic.smokeFree(plan(), entries, now, zone))
        assertEquals(0L, Logic.smokeFree(plan(), entries, start - Logic.HOUR, zone))
    }

    @Test
    fun smokingBeforeQuitDayDoesNotCount() {
        val p = plan(Mode.REDUCE)
        val entries = listOf(smoke(start + Logic.DAY))
        val now = start + 12 * Logic.DAY
        assertEquals(2 * Logic.DAY, Logic.smokeFree(p, entries, now, zone))
    }

    @Test
    fun bestStreakKeepsLongestRun() {
        val entries = listOf(smoke(start + 7 * Logic.DAY), smoke(start + 8 * Logic.DAY))
        val now = start + 10 * Logic.DAY
        assertEquals(7 * Logic.DAY, Logic.bestStreak(plan(), entries, now, zone))
    }

    @Test
    fun savingsSubtractCigarettesSmoked() {
        val entries = List(4) { smoke(start + Logic.HOUR + it) }
        val now = start + 2 * Logic.DAY
        assertEquals(36L, Logic.avoided(plan(), entries, now))
        assertEquals(8100L, Logic.saved(plan(), entries, now))
    }

    @Test
    fun savingsNeverNegative() {
        val entries = List(50) { smoke(start + it) }
        assertEquals(0L, Logic.avoided(plan(), entries, start + Logic.HOUR))
        assertEquals(0L, Logic.saved(plan(), emptyList(), start - Logic.DAY))
    }

    @Test
    fun moneySpentSoFar() {
        val p = plan().copy(smokedMonths = 12)
        assertEquals(1_643_625L, Logic.spentBefore(p))
        assertEquals(0L, Logic.spentBefore(plan()))
        val entries = listOf(smoke(1), smoke(2), Entry(3, Kind.RESIST, "커피"))
        assertEquals(450L, Logic.spentLogged(p, entries))
    }

    @Test
    fun daysToSaveRoundsUp() {
        assertEquals(3L, Logic.daysToSave(plan(), 9001))
        assertEquals(null, Logic.daysToSave(plan().copy(packPrice = 0), 100))
    }

    @Test
    fun patternAnalysis() {
        val entries = listOf(
            Entry(start + 14 * Logic.HOUR, Kind.SMOKE, "커피"),
            Entry(start + 14 * Logic.HOUR + 1, Kind.RESIST, "커피"),
            Entry(start + 9 * Logic.HOUR, Kind.RESIST, "식후"),
        )
        assertEquals("커피" to 2, Logic.topTriggers(entries).first())
        assertEquals(14, Logic.peakHour(entries, zone))
        assertEquals("오후 2시", Logic.hourLabel(14))
        assertEquals("오전 12시", Logic.hourLabel(0))
        val week = Logic.recentDays(entries, first, 7, zone)
        assertEquals(7, week.size)
        assertEquals(DayStat(first, 1, 2), week.last())
    }

    @Test
    fun badgesUnlockByTimeWinsAndMoney() {
        val badges = Logic.badges(3 * Logic.DAY, 1, 10_000).associateBy { it.title }
        assertTrue(badges.getValue("3일 고비").earned)
        assertFalse(badges.getValue("일주일").earned)
        assertTrue(badges.getValue("첫 승리").earned)
        assertTrue(badges.getValue("첫 만 원").earned)
        assertFalse(badges.getValue("5만 원").earned)
    }

    @Test
    fun breathingCycle() {
        assertEquals("들이쉬세요", Logic.breath(0).label)
        assertEquals("잠시 멈춤", Logic.breath(5_000).label)
        assertEquals("내쉬세요", Logic.breath(11_000).label)
        assertEquals(0.5f, Logic.breath(11_000).size, 0.001f)
        assertEquals("들이쉬세요", Logic.breath(14_000).label)
        assertEquals(Logic.FRAME, Logic.breath(0).redrawIn)
        assertEquals(3_000L, Logic.breath(5_000).redrawIn)
    }

    @Test
    fun formatting() {
        assertEquals("1분", Logic.duration(65_000))
        assertEquals("3시간 0분", Logic.duration(3 * Logic.HOUR))
        assertEquals("2일 3시간 5분", Logic.duration(2 * Logic.DAY + 3 * Logic.HOUR + 5 * Logic.MINUTE))
        assertEquals("1,234,500원", Logic.won(1_234_500))
    }

    @Test
    fun entriesSurviveSaveAndSkipBrokenLines() {
        val entries = listOf(smoke(1), Entry(2, Kind.RESIST, "일·공부"))
        assertEquals(entries, Logic.decode(Logic.encode(entries)))
        assertEquals(emptyList<Entry>(), Logic.decode(""))
        assertEquals(listOf(smoke(1)), Logic.decode("broken\n1|SMOKE|커피\nx|SMOKE|a\n3|WHAT|b"))
    }
}
