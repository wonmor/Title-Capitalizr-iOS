package com.orchestrsim.titlecapitalizr

import com.orchestrsim.titlecapitalizr.billing.Features
import com.orchestrsim.titlecapitalizr.billing.ProGate
import com.orchestrsim.titlecapitalizr.billing.ProGate.OwnedPurchase
import com.orchestrsim.titlecapitalizr.billing.ProGate.Source
import com.orchestrsim.titlecapitalizr.billing.ProGate.State
import com.orchestrsim.titlecapitalizr.ui.differences
import com.orchestrsim.titlecapitalizr.ui.wordRanges
import com.orchestrsim.titlecase.StyleGuide
import com.orchestrsim.titlecase.TextTool
import com.orchestrsim.titlecase.TitleCaseEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProGateTest {
    private fun sub(state: State = State.PURCHASED, ack: Boolean = true) = OwnedPurchase(listOf(ProGate.PRO_SUB), state, ack)
    private fun life(state: State = State.PURCHASED) = OwnedPurchase(listOf(ProGate.LIFETIME), state)

    @Test fun productIdsFollowTheSiblingPattern() {
        assertEquals("titlecapitalizr_pro", ProGate.PRO_SUB)
        assertEquals("titlecapitalizr_lifetime", ProGate.LIFETIME)
        assertEquals("monthly", ProGate.BASE_MONTHLY)
        assertEquals("annual", ProGate.BASE_ANNUAL)
        assertEquals("trial-7d", ProGate.TRIAL_OFFER)
    }

    @Test fun nothingOwnedIsFree() {
        val e = ProGate.decide(emptyList(), emptySet())
        assertFalse(e.isPro); assertEquals(Source.NONE, e.source); assertFalse(e.pending)
    }

    @Test fun subscriptionOrLifetimeUnlocks() {
        assertEquals(Source.SUBSCRIPTION, ProGate.decide(listOf(sub()), emptySet()).source)
        assertEquals(Source.LIFETIME, ProGate.decide(listOf(life()), emptySet()).source)
        assertEquals(Source.LIFETIME, ProGate.decide(listOf(sub(), life()), emptySet()).source)
    }

    @Test fun pendingDoesNotUnlockButIsReported() {
        val e = ProGate.decide(listOf(life(State.PENDING)), emptySet())
        assertFalse(e.isPro); assertTrue(e.pending)
        assertEquals("Purchase pending", ProGate.statusLabel(e))
    }

    @Test fun otherAppsProductsDoNotUnlock() {
        assertFalse(ProGate.decide(listOf(OwnedPurchase(listOf("orchrpn_pro", "orchestr_allaccess"), State.PURCHASED)), emptySet()).isPro)
    }

    @Test fun liveListOverridesCacheAndOfflineUsesCache() {
        // Expired subscription: Play no longer lists it, so the cache must not keep Pro.
        assertFalse(ProGate.decide(emptyList(), setOf(ProGate.PRO_SUB)).isPro)
        // Offline launch: Play could not be asked, the last known ownership decides.
        assertEquals(Source.SUBSCRIPTION, ProGate.decide(null, setOf(ProGate.PRO_SUB)).source)
        assertEquals(Source.LIFETIME, ProGate.decide(null, setOf(ProGate.LIFETIME, ProGate.PRO_SUB)).source)
        assertFalse(ProGate.decide(null, emptySet()).isPro)
    }

    @Test fun cacheKeepsOnlyOwnPurchasedProducts() {
        val c = ProGate.toCache(listOf(sub(), life(State.PENDING), OwnedPurchase(listOf("other_app"), State.PURCHASED)))
        assertEquals(setOf(ProGate.PRO_SUB), c)
    }

    @Test fun acknowledgement() {
        assertTrue(ProGate.needsAcknowledgement(sub(ack = false)))
        assertFalse(ProGate.needsAcknowledgement(sub(ack = true)))
        assertFalse(ProGate.needsAcknowledgement(sub(State.PENDING, ack = false)))
    }

    @Test fun paywallOrderIsYearlyMonthlyLifetime() {
        val rows = listOf(ProGate.LIFETIME to null, ProGate.PRO_SUB to "monthly", ProGate.PRO_SUB to "annual")
        assertEquals(listOf(ProGate.PRO_SUB to "annual", ProGate.PRO_SUB to "monthly", ProGate.LIFETIME to null), rows.sortedBy { ProGate.rank(it.first, it.second) })
        assertEquals("Pro Yearly", ProGate.title(ProGate.PRO_SUB, "annual"))
        assertEquals("Pro Monthly", ProGate.title(ProGate.PRO_SUB, "monthly"))
        assertEquals("Pro Lifetime", ProGate.title(ProGate.LIFETIME, null))
        assertEquals("1 week", ProGate.trialLabel("P1W"))
        assertEquals("1 week", ProGate.trialLabel("P7D"))
    }

    @Test fun copyHasNoMiddleDots() {
        val all = listOf(ProGate.PRO_SUB to "annual", ProGate.PRO_SUB to "monthly", ProGate.LIFETIME to null)
            .flatMap { (p, b) -> listOf(ProGate.title(p, b), ProGate.subtitle(p, b), ProGate.period(b)) } +
            Features.Feature.entries.map { it.label } + Source.entries.map { ProGate.statusLabel(ProGate.Entitlement(it, false)) }
        for (s in all) assertFalse(s, s.contains("·") || s.contains("•"))
    }
}

class FeaturesTest {
    @Test fun freeTierGuides() {
        assertEquals(setOf(StyleGuide.APA, StyleGuide.MLA), StyleGuide.entries.filter { Features.guideAllowed(it, false) }.toSet())
        assertTrue(StyleGuide.entries.all { Features.guideAllowed(it, true) })
    }

    @Test fun lockedGuideFallsBackToAFreeOne() {
        assertEquals(StyleGuide.MLA, Features.effectiveGuide(StyleGuide.CHICAGO, false))
        assertEquals(StyleGuide.APA, Features.effectiveGuide(StyleGuide.IEEE, false))
        assertEquals(StyleGuide.MLA, Features.effectiveGuide(StyleGuide.MLA, false))
        assertEquals(StyleGuide.CHICAGO, Features.effectiveGuide(StyleGuide.CHICAGO, true))
    }

    @Test fun freeTextTools() {
        assertEquals(setOf(TextTool.UPPER, TextTool.LOWER, TextTool.SENTENCE, TextTool.TRIM_SPACES, TextTool.REMOVE_LINE_BREAKS),
            TextTool.entries.filter { Features.toolAllowed(it, false) }.toSet())
        assertTrue(TextTool.entries.all { Features.toolAllowed(it, true) })
    }

    @Test fun threeVariantSetsADay() {
        assertEquals(3, Features.variantSetsLeft(false, "2026-12-02", null, 0))
        assertEquals(1, Features.variantSetsLeft(false, "2026-12-02", "2026-12-02", 2))
        assertEquals(0, Features.variantSetsLeft(false, "2026-12-02", "2026-12-02", 5))
        assertEquals(3, Features.variantSetsLeft(false, "2026-12-03", "2026-12-02", 3)) // a new day resets
        assertNull(Features.variantSetsLeft(true, "2026-12-02", "2026-12-02", 99))
    }

    @Test fun everyProFeatureNeedsPro() {
        for (f in Features.Feature.entries) { assertFalse(Features.allowed(f, false)); assertTrue(Features.allowed(f, true)) }
    }
}

class ResultViewTest {
    @Test fun wordRangesPointAtEachWord() {
        val r = TitleCaseEngine.convert("“the man” in the high-castle: a study", StyleGuide.APA)
        val ranges = wordRanges(r)
        assertEquals(r.words.size, ranges.size)
        for ((w, range) in r.words.zip(ranges)) assertEquals(w.output, r.text.substring(range.first, range.last + 1))
    }

    @Test fun compareMarksTheOddOneOut() {
        val rs = listOf(StyleGuide.APA, StyleGuide.MLA, StyleGuide.AP).map { TitleCaseEngine.convert("the man in the high castle", it) }
        val d = differences(rs)
        assertEquals(listOf(emptySet<Int>(), emptySet(), emptySet()), d)
        val two = listOf(StyleGuide.APA, StyleGuide.CHICAGO).map { TitleCaseEngine.convert("a walk through the woods", it) }
        val d2 = differences(two)
        assertEquals(setOf(2), d2[0]) // APA "Through" vs Chicago "through": both marked
        assertEquals(setOf(2), d2[1])
        val three = listOf(StyleGuide.APA, StyleGuide.AP, StyleGuide.CHICAGO).map { TitleCaseEngine.convert("a walk through the woods", it) }
        val d3 = differences(three)
        assertEquals(listOf(emptySet(), emptySet(), setOf(2)), d3)
    }
}
