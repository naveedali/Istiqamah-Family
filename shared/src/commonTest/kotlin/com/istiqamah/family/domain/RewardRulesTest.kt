package com.istiqamah.family.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RewardRulesTest {
    @Test fun raisingByAQuarterRoundsUpToFiveStars() {
        assertEquals(50, RewardRules.raisedPrice(40))
        assertEquals(100, RewardRules.raisedPrice(80))
        assertEquals(190, RewardRules.raisedPrice(150)) // 187.5
        assertEquals(125, RewardRules.raisedPrice(100)) // exact stays exact
        assertEquals(10, RewardRules.raisedPrice(7)) // 8.75
        assertEquals(5, RewardRules.raisedPrice(1))
        assertEquals(RewardRules.MAX_PRICE, RewardRules.raisedPrice(RewardRules.MAX_PRICE))
    }

    @Test fun childRewardsAreOnlyForThatChild() {
        assertTrue(RewardRules.isVisibleTo(RewardScope.CHILD, 3, 3))
        assertFalse(RewardRules.isVisibleTo(RewardScope.CHILD, 3, 4))
        assertTrue(RewardRules.isVisibleTo(RewardScope.SHARED, null, 4))
        assertTrue(RewardRules.isVisibleTo(RewardScope.FAMILY_GOAL, null, 4))
    }

    @Test fun suggestionsMatchThePlan() {
        assertEquals(listOf(40, 80, 150, 300), RewardRules.SUGGESTIONS.map { it.price })
        assertEquals(RewardScope.FAMILY_GOAL, RewardRules.SUGGESTIONS.last().scope)
    }
}
