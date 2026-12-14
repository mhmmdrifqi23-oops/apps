package com.example.data.util

import com.example.data.model.PaymentMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.SplitCalculation
import com.example.data.model.TransactionSummary
import com.example.data.model.WeeklyRecap
import com.example.data.model.WorkshopTransaction
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val ID_LOCALE = Locale.Builder().setLanguage("id").setRegion("ID").build()

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(ID_LOCALE)
    return if (amount < 0) {
        "-Rp ${formatter.format(-amount)}"
    } else {
        "Rp ${formatter.format(amount)}"
    }
}

fun parseDigitsOnly(raw: String): Long =
    raw.filter { it.isDigit() }.take(10).toLongOrNull() ?: 0L

fun calculateWorkshopSplit(
    totalCustomerPartsPrice: Long,
    serviceFee: Long,
    grossAmount: Long,
    totalPartsCost: Long,
    kioskFee: Long,
    workerShare: Long,
    mySharePercent: Int
): SplitCalculation {
    val clampedPct = mySharePercent.coerceIn(0, 100)
    val partnerPct = 100 - clampedPct
    val calculatedItemizedTotal = totalCustomerPartsPrice + serviceFee
    val netProfit = grossAmount - totalPartsCost - kioskFee - workerShare
    val myShareAmount = (netProfit * clampedPct) / 100L
    val partnerShareAmount = netProfit - myShareAmount
    return SplitCalculation(
        totalCustomerPartsPrice = totalCustomerPartsPrice,
        serviceFee = serviceFee,
        calculatedItemizedTotal = calculatedItemizedTotal,
        grossAmount = grossAmount,
        totalPartsCost = totalPartsCost,
        kioskFee = kioskFee,
        workerShare = workerShare,
        netProfit = netProfit,
        mySharePercent = clampedPct,
        partnerSharePercent = partnerPct,
        myShareAmount = myShareAmount,
        partnerShareAmount = partnerShareAmount
    )
}

fun generateReceiptNumber(dateMillis: Long): String {
    val fmt = SimpleDateFormat("yyMMdd-HHmm", ID_LOCALE)
    val suffix = ((dateMillis % 900) + 100).toInt()
    return "KK-${fmt.format(Date(dateMillis))}-$suffix"
}

fun formatDateTimeId(millis: Long): String {
    if (millis <= 0L) return "-"
    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", ID_LOCALE)
    return fmt.format(Date(millis))
}

fun formatDateShortId(millis: Long): String {
    if (millis <= 0L) return "-"
    val fmt = SimpleDateFormat("EEE, dd MMM yyyy", ID_LOCALE)
    return fmt.format(Date(millis))
}

fun getMondayStartMillis(timeMillis: Long): Long {
    val cal = Calendar.getInstance(ID_LOCALE).apply {
        firstDayOfWeek = Calendar.MONDAY
        timeInMillis = timeMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val dayOfWeek = get(Calendar.DAY_OF_WEEK)
        val diffFromMonday = when (dayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
        add(Calendar.DAY_OF_MONTH, -diffFromMonday)
    }
    return cal.timeInMillis
}

fun getSundayEndMillis(mondayStartMillis: Long): Long {
    val cal = Calendar.getInstance(ID_LOCALE).apply {
        timeInMillis = mondayStartMillis
        add(Calendar.DAY_OF_MONTH, 6)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return cal.timeInMillis
}

fun formatWeekRangeId(startMillis: Long, endMillis: Long): String {
    val startFmt = SimpleDateFormat("dd MMM", ID_LOCALE)
    val endFmt = SimpleDateFormat("dd MMM yyyy", ID_LOCALE)
    return "Sen, ${startFmt.format(Date(startMillis))} – Min, ${endFmt.format(Date(endMillis))}"
}

fun summarizeTransactions(transactions: List<WorkshopTransaction>): TransactionSummary {
    var totalGross = 0L
    var totalCash = 0L
    var totalQris = 0L
    var totalParts = 0L
    var totalKiosk = 0L
    var totalWorker = 0L
    var totalNet = 0L
    var totalMy = 0L
    var totalPartner = 0L
    var partnerSettled = 0L
    var partnerPending = 0L
    var settledCount = 0
    var pendingCount = 0

    for (tx in transactions) {
        totalGross += tx.grossAmount
        if (tx.paymentMethodEnum() == PaymentMethod.CASH) {
            totalCash += tx.grossAmount
        } else {
            totalQris += tx.grossAmount
        }
        totalParts += tx.totalPartsCost
        totalKiosk += tx.kioskFee
        totalWorker += tx.workerShare
        totalNet += tx.netProfit
        totalMy += tx.myShareAmount
        totalPartner += tx.partnerShareAmount
        if (tx.settlementStatusEnum() == SettlementStatus.SETTLED) {
            partnerSettled += tx.partnerShareAmount
            settledCount++
        } else {
            partnerPending += tx.partnerShareAmount
            pendingCount++
        }
    }

    return TransactionSummary(
        transactionCount = transactions.size,
        totalGross = totalGross,
        totalCash = totalCash,
        totalQris = totalQris,
        totalPartsCost = totalParts,
        totalKioskFee = totalKiosk,
        totalWorkerShare = totalWorker,
        totalNetProfit = totalNet,
        totalMyShare = totalMy,
        totalPartnerShare = totalPartner,
        partnerSettledAmount = partnerSettled,
        partnerPendingAmount = partnerPending,
        settledCount = settledCount,
        pendingCount = pendingCount
    )
}

fun groupTransactionsByWeek(transactions: List<WorkshopTransaction>): List<WeeklyRecap> {
    if (transactions.isEmpty()) return emptyList()
    val grouped = transactions.groupBy { tx ->
        val millis = if (tx.transactionDateMillis > 0L) tx.transactionDateMillis
        else tx.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        getMondayStartMillis(millis)
    }
    return grouped.entries
        .sortedByDescending { it.key }
        .map { (mondayMillis, list) ->
            val sundayMillis = getSundayEndMillis(mondayMillis)
            val sortedList = list.sortedByDescending { it.transactionDateMillis }
            WeeklyRecap(
                weekStartMillis = mondayMillis,
                weekEndMillis = sundayMillis,
                periodLabel = formatWeekRangeId(mondayMillis, sundayMillis),
                transactions = sortedList,
                summary = summarizeTransactions(sortedList)
            )
        }
}
