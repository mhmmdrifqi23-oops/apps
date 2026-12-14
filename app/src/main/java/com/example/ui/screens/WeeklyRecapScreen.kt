package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.SettlementStatus
import com.example.data.model.WeeklyRecap
import com.example.data.model.WorkshopTransaction
import com.example.data.util.formatDateShortId
import com.example.data.util.formatRupiah
import com.example.data.util.rememberDecodedProofBitmap
import com.example.ui.components.EmptyWorkshopState
import com.example.ui.components.RupiahSummaryRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BuyOrange
import com.example.ui.theme.CashGreen
import com.example.ui.theme.CashGreenBg
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium
import com.example.ui.theme.PartnerPendingAmber
import com.example.ui.theme.PartnerPendingBg
import com.example.ui.theme.QrisBlue
import com.example.ui.theme.QrisBlueBg
import com.example.ui.viewmodel.UiState

@Composable
fun WeeklyRecapScreen(
    transactionsState: UiState<List<WorkshopTransaction>>,
    weeklyRecaps: List<WeeklyRecap>,
    onMarkWeekSettlement: (WeeklyRecap, SettlementStatus) -> Unit,
    onToggleTransactionSettlement: (WorkshopTransaction) -> Unit,
    onPrintReceipt: (WorkshopTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    var proofTxToZoom by remember { mutableStateOf<WorkshopTransaction?>(null) }

    if (proofTxToZoom != null) {
        val target = proofTxToZoom!!
        val bmp = rememberDecodedProofBitmap(target.proofImageBase64)
        if (bmp != null) {
            ProofImageZoomDialog(
                bitmap = bmp,
                title = "Bukti ${target.paymentMethodEnum().label} • ${target.customerOrPlate}",
                onDismiss = { proofTxToZoom = null }
            )
        }
    }

    when (transactionsState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyWorkshopState(
                    icon = Icons.Default.CalendarMonth,
                    title = "Gagal Memuat Rekap Mingguan",
                    subtitle = transactionsState.message
                )
            }
        }

        is UiState.Success -> {
            if (weeklyRecaps.isEmpty()) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyWorkshopState(
                        icon = Icons.Default.CalendarMonth,
                        title = "Belum Ada Rekap Mingguan",
                        subtitle = "Transaksi yang Anda simpan akan otomatis dikelompokkan per minggu (Senin–Minggu) di halaman ini."
                    )
                }
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(weeklyRecaps, key = { it.weekStartMillis }) { recap ->
                        WeeklyRecapCard(
                            recap = recap,
                            onMarkWeekSettled = { onMarkWeekSettlement(recap, SettlementStatus.SETTLED) },
                            onToggleTransactionSettlement = onToggleTransactionSettlement,
                            onPrintReceipt = onPrintReceipt,
                            onViewProof = { tx -> proofTxToZoom = tx }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyRecapCard(
    recap: WeeklyRecap,
    onMarkWeekSettled: () -> Unit,
    onToggleTransactionSettlement: (WorkshopTransaction) -> Unit,
    onPrintReceipt: (WorkshopTransaction) -> Unit,
    onViewProof: (WorkshopTransaction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val s = recap.summary
    val allSettled = s.pendingCount == 0

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = recap.periodLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(
                            label = "${s.transactionCount} Transaksi",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        StatusBadge(
                            label = if (allSettled) "Semua Lunas Disetor" else "${s.pendingCount} Belum Disetor",
                            containerColor = if (allSettled) CashGreenBg else PartnerPendingBg,
                            contentColor = if (allSettled) CashGreen else PartnerPendingAmber
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Dana Masuk",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatRupiah(s.totalGross),
                            style = MonoAmountLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = CashGreenBg,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("Cash", style = MaterialTheme.typography.labelSmall, color = CashGreen)
                                Text(formatRupiah(s.totalCash), style = MonoAmountMedium, color = CashGreen)
                            }
                        }
                        Surface(
                            color = QrisBlueBg,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("QRIS", style = MaterialTheme.typography.labelSmall, color = QrisBlue)
                                Text(formatRupiah(s.totalQris), style = MonoAmountMedium, color = QrisBlue)
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RupiahSummaryRow(
                    label = "Total Potongan Beli Part Baru",
                    amount = s.totalPartsCost,
                    prefixSign = "- ",
                    valueColor = BuyOrange
                )
                RupiahSummaryRow(
                    label = "Total Kas Kios",
                    amount = s.totalKioskFee,
                    prefixSign = "- "
                )
                RupiahSummaryRow(
                    label = "Total Bagian / Upah Pekerja",
                    amount = s.totalWorkerShare,
                    prefixSign = "- "
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RupiahSummaryRow(
                    label = "Total Sisa Bersih",
                    amount = s.totalNetProfit,
                    isBold = true,
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Jatah Pribadi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatRupiah(s.totalMyShare),
                            style = MonoAmountMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Total Hak Setoran Partner",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatRupiah(s.totalPartnerShare),
                            style = MonoAmountMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = CashGreenBg,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Sudah Disetor (${s.settledCount})",
                            style = MaterialTheme.typography.labelSmall,
                            color = CashGreen
                        )
                        Text(
                            text = formatRupiah(s.partnerSettledAmount),
                            style = MonoAmountMedium,
                            color = CashGreen
                        )
                    }
                }
                Surface(
                    color = PartnerPendingBg,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Belum Disetor (${s.pendingCount})",
                            style = MaterialTheme.typography.labelSmall,
                            color = PartnerPendingAmber
                        )
                        Text(
                            text = formatRupiah(s.partnerPendingAmount),
                            style = MonoAmountMedium,
                            color = PartnerPendingAmber
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!allSettled) {
                    Button(
                        onClick = onMarkWeekSettled,
                        colors = ButtonDefaults.buttonColors(containerColor = CashGreen),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settle_week_btn_${recap.weekStartMillis}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tandai Minggu Sudah Disetor")
                    }
                }

                OutlinedButton(
                    onClick = { expanded = !expanded },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .let { if (allSettled) it.weight(1f) else it }
                        .height(48.dp)
                        .testTag("expand_week_btn_${recap.weekStartMillis}")
                ) {
                    Text(if (expanded) "Tutup Rincian" else "Lihat Rincian")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    recap.transactions.forEach { tx ->
                        val isTxSettled = tx.settlementStatusEnum() == SettlementStatus.SETTLED
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.customerOrPlate,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${formatDateShortId(tx.transactionDateMillis)} • Partner: ${formatRupiah(tx.partnerShareAmount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (tx.hasProofImage()) {
                                        IconButton(onClick = { onViewProof(tx) }) {
                                            Icon(
                                                imageVector = Icons.Default.Image,
                                                contentDescription = "Lihat bukti foto ${tx.customerOrPlate}",
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                    TextButton(onClick = { onToggleTransactionSettlement(tx) }) {
                                        Icon(
                                            imageVector = if (isTxSettled) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = if (isTxSettled) CashGreen else PartnerPendingAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isTxSettled) "Disetor" else "Belum",
                                            color = if (isTxSettled) CashGreen else PartnerPendingAmber
                                        )
                                    }
                                    IconButton(onClick = { onPrintReceipt(tx) }) {
                                        Icon(
                                            imageVector = Icons.Default.Print,
                                            contentDescription = "Cetak resi ${tx.customerOrPlate}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
