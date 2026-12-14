package com.example

import com.example.data.model.PartItem
import com.example.data.model.PartSourceType
import com.example.data.model.PaymentMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.WorkshopTransaction
import com.example.data.util.calculateWorkshopSplit
import com.example.data.util.formatRupiah
import com.example.data.util.getMondayStartMillis
import com.example.data.util.groupTransactionsByWeek
import com.example.data.util.summarizeTransactions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class KasKakiLogicTest {

    @Test
    fun mixedSparepartsCustomerPriceServiceFeeAndSplitCalculationIsExact() {
        val parts = listOf(
            PartItem(
                name = "Ball Joint",
                sourceType = PartSourceType.STOCK.name,
                buyPrice = 150_000L, // Stok Ada -> internal deduction Rp 0
                customerPrice = 250_000L
            ),
            PartItem(
                name = "Tie Rod",
                sourceType = PartSourceType.BUY_NEW.name,
                buyPrice = 220_000L,
                customerPrice = 350_000L
            ),
            PartItem(
                name = "Bushing Arm",
                sourceType = PartSourceType.BUY_NEW.name,
                buyPrice = 80_000L,
                customerPrice = 150_000L
            )
        )
        val totalPartsCost = parts.sumOf { it.effectiveCost() }
        val totalCustomerPartsPrice = parts.sumOf { it.customerPrice }
        val serviceFee = 250_000L
        assertEquals(300_000L, totalPartsCost)
        assertEquals(750_000L, totalCustomerPartsPrice)

        val calc = calculateWorkshopSplit(
            totalCustomerPartsPrice = totalCustomerPartsPrice,
            serviceFee = serviceFee,
            grossAmount = totalCustomerPartsPrice + serviceFee,
            totalPartsCost = totalPartsCost,
            kioskFee = 50_000L,
            workerShare = 150_000L,
            mySharePercent = 60
        )
        assertEquals(1_000_000L, calc.calculatedItemizedTotal)
        assertEquals(1_000_000L, calc.grossAmount)
        assertEquals(500_000L, calc.netProfit)
        assertEquals(60, calc.mySharePercent)
        assertEquals(40, calc.partnerSharePercent)
        assertEquals(300_000L, calc.myShareAmount)
        assertEquals(200_000L, calc.partnerShareAmount)
    }

    @Test
    fun weeklyGroupingUsesMondayToSundayBoundaries() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val mondayMillis = cal.timeInMillis
        cal.set(2026, Calendar.DECEMBER, 13, 21, 0, 0)
        val sundayMillis = cal.timeInMillis
        cal.set(2026, Calendar.DECEMBER, 14, 9, 0, 0)
        val nextMondayMillis = cal.timeInMillis

        assertEquals(getMondayStartMillis(mondayMillis), getMondayStartMillis(sundayMillis))
        assertTrue(getMondayStartMillis(nextMondayMillis) > getMondayStartMillis(sundayMillis))

        val txs = listOf(
            WorkshopTransaction(
                id = "1",
                grossAmount = 600_000L,
                paymentMethod = PaymentMethod.CASH.name,
                totalPartsCost = 100_000L,
                kioskFee = 50_000L,
                workerShare = 50_000L,
                netProfit = 400_000L,
                myShareAmount = 200_000L,
                partnerShareAmount = 200_000L,
                settlementStatus = SettlementStatus.SETTLED.name,
                transactionDateMillis = mondayMillis
            ),
            WorkshopTransaction(
                id = "2",
                grossAmount = 400_000L,
                paymentMethod = PaymentMethod.QRIS.name,
                totalPartsCost = 0L,
                kioskFee = 50_000L,
                workerShare = 50_000L,
                netProfit = 300_000L,
                myShareAmount = 150_000L,
                partnerShareAmount = 150_000L,
                settlementStatus = SettlementStatus.PENDING.name,
                transactionDateMillis = sundayMillis
            ),
            WorkshopTransaction(
                id = "3",
                grossAmount = 500_000L,
                paymentMethod = PaymentMethod.CASH.name,
                netProfit = 500_000L,
                myShareAmount = 250_000L,
                partnerShareAmount = 250_000L,
                settlementStatus = SettlementStatus.PENDING.name,
                transactionDateMillis = nextMondayMillis
            )
        )

        val recaps = groupTransactionsByWeek(txs)
        assertEquals(2, recaps.size)
        assertEquals(1, recaps[0].summary.transactionCount)
        assertEquals(2, recaps[1].summary.transactionCount)
        assertEquals(600_000L, recaps[1].summary.totalCash)
        assertEquals(400_000L, recaps[1].summary.totalQris)
        assertEquals(200_000L, recaps[1].summary.partnerSettledAmount)
        assertEquals(150_000L, recaps[1].summary.partnerPendingAmount)

        val allSummary = summarizeTransactions(txs)
        assertEquals(1_500_000L, allSummary.totalGross)
        assertEquals("Rp 1.500.000", formatRupiah(allSummary.totalGross))
    }
}
