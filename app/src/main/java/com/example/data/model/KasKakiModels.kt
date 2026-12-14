package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    QRIS("QRIS");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class InputBy(val label: String) {
    SAYA("Saya"),
    PARTNER("Partner");

    companion object {
        fun fromRaw(raw: String?): InputBy =
            entries.firstOrNull { it.name == raw } ?: SAYA
    }
}

enum class PartSourceType(val label: String) {
    STOCK("Stok Ada"),
    BUY_NEW("Beli Baru");

    companion object {
        fun fromRaw(raw: String?): PartSourceType =
            entries.firstOrNull { it.name == raw } ?: STOCK
    }
}

enum class SettlementStatus(val label: String) {
    PENDING("Belum Disetor"),
    SETTLED("Sudah Disetor");

    companion object {
        fun fromRaw(raw: String?): SettlementStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class PartItem(
    val name: String = "",
    val sourceType: String = PartSourceType.STOCK.name,
    val buyPrice: Long = 0L,
    val customerPrice: Long = 0L
) {
    fun sourceEnum(): PartSourceType = PartSourceType.fromRaw(sourceType)
    fun effectiveCost(): Long = if (sourceEnum() == PartSourceType.BUY_NEW) buyPrice.coerceAtLeast(0L) else 0L
}

data class DraftPartItem(
    val localId: String,
    val name: String = "",
    val sourceType: PartSourceType = PartSourceType.STOCK,
    val buyPriceText: String = "",
    val customerPriceText: String = ""
) {
    fun parsedBuyPrice(): Long =
        if (sourceType == PartSourceType.BUY_NEW) {
            buyPriceText.filter { it.isDigit() }.take(10).toLongOrNull() ?: 0L
        } else {
            0L
        }

    fun parsedCustomerPrice(): Long =
        customerPriceText.filter { it.isDigit() }.take(10).toLongOrNull() ?: 0L
}

@Keep
@IgnoreExtraProperties
data class WorkshopProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workshopName: String = "Bengkel Kaki-Kaki KasKaki",
    val workshopAddress: String = "",
    val workshopPhone: String = "",
    val defaultMySharePercent: Long = 50L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkshopTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val receiptNumber: String = "",
    val customerOrPlate: String = "",
    val serviceDescription: String = "",
    val serviceFee: Long = 0L,
    val grossAmount: Long = 0L,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val inputBy: String = InputBy.SAYA.name,
    val parts: List<PartItem> = emptyList(),
    val totalPartsCost: Long = 0L,
    val totalCustomerPartsPrice: Long = 0L,
    val kioskFee: Long = 0L,
    val workerShare: Long = 0L,
    val netProfit: Long = 0L,
    val mySharePercent: Long = 50L,
    val myShareAmount: Long = 0L,
    val partnerShareAmount: Long = 0L,
    val settlementStatus: String = SettlementStatus.PENDING.name,
    val proofImageBase64: String = "",
    val transactionDateMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun paymentMethodEnum(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
    fun inputByEnum(): InputBy = InputBy.fromRaw(inputBy)
    fun settlementStatusEnum(): SettlementStatus = SettlementStatus.fromRaw(settlementStatus)
    fun hasProofImage(): Boolean = proofImageBase64.isNotBlank()
}

data class TransactionDraft(
    val customerOrPlate: String = "",
    val serviceDescription: String = "",
    val serviceFeeText: String = "",
    val grossAmountText: String = "",
    val autoSyncGross: Boolean = true,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val inputBy: InputBy = InputBy.SAYA,
    val parts: List<DraftPartItem> = listOf(DraftPartItem(localId = "part_1")),
    val kioskFeeText: String = "0",
    val workerShareText: String = "0",
    val mySharePercent: Int = 50,
    val settlementStatus: SettlementStatus = SettlementStatus.PENDING,
    val proofImageBase64: String = ""
)

data class SplitCalculation(
    val totalCustomerPartsPrice: Long,
    val serviceFee: Long,
    val calculatedItemizedTotal: Long,
    val grossAmount: Long,
    val totalPartsCost: Long,
    val kioskFee: Long,
    val workerShare: Long,
    val netProfit: Long,
    val mySharePercent: Int,
    val partnerSharePercent: Int,
    val myShareAmount: Long,
    val partnerShareAmount: Long
)

data class TransactionSummary(
    val transactionCount: Int = 0,
    val totalGross: Long = 0L,
    val totalCash: Long = 0L,
    val totalQris: Long = 0L,
    val totalPartsCost: Long = 0L,
    val totalKioskFee: Long = 0L,
    val totalWorkerShare: Long = 0L,
    val totalNetProfit: Long = 0L,
    val totalMyShare: Long = 0L,
    val totalPartnerShare: Long = 0L,
    val partnerSettledAmount: Long = 0L,
    val partnerPendingAmount: Long = 0L,
    val settledCount: Int = 0,
    val pendingCount: Int = 0
)

data class WeeklyRecap(
    val weekStartMillis: Long,
    val weekEndMillis: Long,
    val periodLabel: String,
    val transactions: List<WorkshopTransaction>,
    val summary: TransactionSummary
)
