package com.example

import com.example.data.firebase.MmcBoltRepository
import com.example.domain.model.AssistantId
import com.example.domain.model.BoltDiscountVoucher
import com.example.domain.model.BoltExchangeWallet
import com.example.domain.model.PlanCatalogHelper
import com.example.domain.model.PlanTier
import com.example.domain.model.SubscriptionPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionPlanPolicyTest {

    @Test
    fun defaultProPlan_isCompletelyUnlimited() {
        val pro = MmcBoltRepository.defaultPlans().first { it.id == PlanTier.PRO.id }

        assertEquals(-1L, pro.questionLimit)
        assertEquals("unlimited", pro.questionWindow)
        assertEquals(-1L, pro.imageLimit)
        assertEquals("unlimited", pro.imageWindow)
        assertTrue(pro.freeImagesEnabled)
        assertTrue(pro.enabled)
        assertEquals(AssistantId.entries.map { it.name }.toSet(), pro.allowedAssistants.toSet())
    }

    @Test
    fun mergeWithDefaultPlans_removesLegacyLimitsFromProPlanWhilePreservingPricing() {
        val stalePro = SubscriptionPlan(
            id = PlanTier.PRO.id,
            name = "PRO",
            monthlyPricePkr = 1999L,
            yearlyPricePkr = 19990L,
            questionLimit = 1000L,
            questionWindow = "daily",
            imageLimit = 10L,
            imageWindow = "daily",
            allowedAssistants = listOf(AssistantId.FRIDAY.name, AssistantId.MMC_BOLT.name),
            freeImagesEnabled = false,
            enabled = true
        )

        val merged = MmcBoltRepository.mergeWithDefaultPlans(listOf(stalePro))
        val pro = merged.first { it.id == PlanTier.PRO.id }

        assertEquals(1999L, pro.monthlyPricePkr)
        assertEquals(19990L, pro.yearlyPricePkr)
        assertEquals(-1L, pro.questionLimit)
        assertEquals("unlimited", pro.questionWindow)
        assertEquals(-1L, pro.imageLimit)
        assertEquals("unlimited", pro.imageWindow)
        assertTrue(pro.freeImagesEnabled)
        assertEquals(AssistantId.entries.map { it.name }.toSet(), pro.allowedAssistants.toSet())
    }

    @Test
    fun normalizePlan_keepsFreePlanLimitsIntact() {
        val free = MmcBoltRepository.defaultPlans().first { it.id == PlanTier.FREE.id }
        val normalized = MmcBoltRepository.normalizePlan(free)

        assertEquals(100L, normalized.questionLimit)
        assertEquals("rolling_hour", normalized.questionWindow)
        assertEquals(1L, normalized.imageLimit)
        assertEquals("rolling_hour", normalized.imageWindow)
        assertEquals(listOf(AssistantId.FRIDAY.name), normalized.allowedAssistants)
    }

    @Test
    fun planCatalogHelper_computesSpecsSavingsVouchersAndDurations() {
        val free = MmcBoltRepository.defaultPlans().first { it.id == PlanTier.FREE.id }
        val pro = MmcBoltRepository.defaultPlans().first { it.id == PlanTier.PRO.id }
        val plus = MmcBoltRepository.defaultPlans().first { it.id == PlanTier.MMC_PLUS.id }

        assertEquals("Bolt Starter", free.name)
        assertEquals("Bolt Pro", pro.name)
        assertEquals("MMC+ Ultra", plus.name)
        assertEquals(990L, pro.monthlyPricePkr)
        assertEquals(8900L, pro.yearlyPricePkr)
        assertEquals(1990L, plus.monthlyPricePkr)
        assertEquals(16900L, plus.yearlyPricePkr)

        val legacyRenamed = MmcBoltRepository.normalizePlan(pro.copy(name = "PRO"))
        assertEquals("Bolt Pro", legacyRenamed.name)

        val proSpec = PlanCatalogHelper.specFor(pro)
        val plusSpec = PlanCatalogHelper.specFor(plus)
        assertEquals("BEST VALUE", proSpec.badge)
        assertEquals("10 BP / min (1.25x)", proSpec.bpEarnRateLabel)
        assertEquals("2x BP • ULTRA", plusSpec.badge)
        assertEquals("16 BP / min (2x BP)", plusSpec.bpEarnRateLabel)

        assertEquals(25, PlanCatalogHelper.yearlySavingsPercent(pro.monthlyPricePkr, pro.yearlyPricePkr))
        assertEquals(29, PlanCatalogHelper.yearlySavingsPercent(plus.monthlyPricePkr, plus.yearlyPricePkr))
        assertEquals(742L, PlanCatalogHelper.effectiveMonthlyOnYearly(pro.yearlyPricePkr))
        assertEquals(0, PlanCatalogHelper.yearlySavingsPercent(0L, 0L))

        val activeVoucher = BoltDiscountVoucher("v1", "BP250-ABC", discountPkr = 250L, createdAtMs = 1000L, used = false)
        val usedVoucher = activeVoucher.copy(used = true)
        val hugeVoucher = BoltDiscountVoucher("v2", "BP9999", discountPkr = 2000L, createdAtMs = 1000L, used = false)

        assertEquals(740L, PlanCatalogHelper.applyVoucherDiscount(990L, activeVoucher))
        assertEquals(990L, PlanCatalogHelper.applyVoucherDiscount(990L, usedVoucher))
        assertEquals(100L, PlanCatalogHelper.applyVoucherDiscount(500L, hugeVoucher))

        val refNote = PlanCatalogHelper.buildPaymentReferenceNote("TXN-7788", activeVoucher)
        assertTrue(refNote != null && refNote.contains("BP250-ABC") && refNote.contains("TXN-7788"))
        assertTrue((refNote?.length ?: 0) <= 120)

        assertEquals("Expired", PlanCatalogHelper.formatRemainingDuration(expiresAtMs = 1000L, nowMs = 2000L))
        assertEquals("2h 30m left", PlanCatalogHelper.formatRemainingDuration(expiresAtMs = 9_001_000L, nowMs = 1_000L))
    }

    @Test
    fun boltExchangeWallet_checksPassActivationWindows() {
        val now = 100_000L
        val walletWithSinglePass = BoltExchangeWallet(
            boltPassExpiresAtMs = now + 5_000L,
            codderPassExpiresAtMs = now - 1L
        )
        assertTrue(walletWithSinglePass.hasActiveBoltPass(now))
        assertFalse(walletWithSinglePass.hasActiveCodderPass(now))
        assertFalse(walletWithSinglePass.hasActiveAllAccessPass(now))

        val walletWithAllAccess = BoltExchangeWallet(allAccessPassExpiresAtMs = now + 60_000L)
        assertTrue(walletWithAllAccess.hasActiveAllAccessPass(now))
        assertTrue(walletWithAllAccess.hasActiveBoltPass(now))
        assertTrue(walletWithAllAccess.hasActiveCodderPass(now))
    }
}
