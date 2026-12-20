package com.istiqamah.family.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AgeBandTest {
    @Test fun bandsFollowThePlan() {
        assertEquals(AgeBand.EARLY_LEARNER, AgeBand.forBirthYear(2021, 2026)) // 5
        assertEquals(AgeBand.EARLY_LEARNER, AgeBand.forBirthYear(2024, 2026)) // 2, under four
        assertEquals(AgeBand.SALAH_LEARNER, AgeBand.forBirthYear(2019, 2026)) // 7
        assertEquals(AgeBand.SALAH_LEARNER, AgeBand.forBirthYear(2017, 2026)) // 9
        assertEquals(AgeBand.YOUNG_PRACTISER, AgeBand.forBirthYear(2016, 2026)) // 10
        assertEquals(AgeBand.YOUNG_PRACTISER, AgeBand.forBirthYear(2010, 2026)) // 16, over fourteen
    }

    @Test fun earlyLearnersPickOneOrTwoPracticePrayers() {
        assertTrue(AgeBand.EARLY_LEARNER.isValidTarget(setOf(Prayer.DHUHR)))
        assertTrue(AgeBand.EARLY_LEARNER.isValidTarget(AgeBand.EARLY_LEARNER.defaultTargetPrayers))
        assertFalse(AgeBand.EARLY_LEARNER.isValidTarget(emptySet()))
        assertFalse(AgeBand.EARLY_LEARNER.isValidTarget(setOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR)))
        assertFalse(AgeBand.SALAH_LEARNER.isValidTarget(setOf(Prayer.FAJR)))
        assertEquals(5, AgeBand.SALAH_LEARNER.defaultTargetPrayers.size)
    }

    @Test fun onlyTenAndOverCanSelfLog() {
        assertFalse(AgeBand.SALAH_LEARNER.canSelfLog)
        assertTrue(AgeBand.YOUNG_PRACTISER.canSelfLog)
    }
}

class StarRulesTest {
    private val rules = StarRules()

    @Test fun defaultStarTable() {
        assertEquals(2, rules.starsFor(SalahStatus.PRAYED))
        assertEquals(3, rules.starsFor(SalahStatus.PRAYED_WITH_FAMILY))
        assertEquals(1, rules.starsFor(SalahStatus.PRAYED_LATE))
        assertEquals(0, rules.starsFor(SalahStatus.MISSED))
        assertEquals(30, rules.dailyCap)
    }

    @Test fun capLimitsButNeverGoesNegative() {
        assertEquals(3, capStars(3, earnedTodayElsewhere = 10, dailyCap = 30))
        assertEquals(1, capStars(3, earnedTodayElsewhere = 29, dailyCap = 30))
        assertEquals(0, capStars(3, earnedTodayElsewhere = 30, dailyCap = 30))
        assertEquals(0, capStars(3, earnedTodayElsewhere = 45, dailyCap = 30))
        assertEquals(0, capStars(0, earnedTodayElsewhere = 0, dailyCap = 30))
    }
}

class LanternsTest {
    @Test fun litOnlyWhenEveryTargetPrayerCounts() {
        val target = setOf(Prayer.DHUHR, Prayer.MAGHRIB)
        assertTrue(Lanterns.isLit(target, setOf(Prayer.DHUHR, Prayer.MAGHRIB, Prayer.ASR)))
        assertFalse(Lanterns.isLit(target, setOf(Prayer.DHUHR)))
        assertFalse(Lanterns.isLit(emptySet(), setOf(Prayer.DHUHR)))
    }

    @Test fun weekRunsMondayToSunday() {
        val sunday = LocalDate(2026, 12, 20)
        val week = Lanterns.weekOf(sunday)
        assertEquals(LocalDate(2026, 12, 14), week.first())
        assertEquals(sunday, week.last())
        assertEquals(week, Lanterns.weekOf(LocalDate(2026, 12, 14)))
    }

    @Test fun fiveLitDaysIsAFullLanternWeek() {
        assertFalse(Lanterns.isFullLanternWeek(4))
        assertTrue(Lanterns.isFullLanternWeek(5))
    }
}

class PinTest {
    @Test fun sha256MatchesKnownVectors() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", Sha256.hex(ByteArray(0)))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Sha256.hex("abc".encodeToByteArray()))
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            Sha256.hex("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray()),
        )
    }

    @Test fun verifiesOnlyTheRightPin() {
        val stored = Pin.hash("4821")
        assertTrue(Pin.verify("4821", stored))
        assertFalse(Pin.verify("4822", stored))
        assertFalse(Pin.verify("48", stored))
        assertNotEquals(stored, Pin.hash("4821"), "each hash uses a fresh salt")
    }

    @Test fun rejectsBadFormats() {
        assertFalse(Pin.isValidFormat("12a4"))
        assertFalse(Pin.isValidFormat("12345"))
        assertTrue(Pin.isValidFormat("0000"))
    }
}
