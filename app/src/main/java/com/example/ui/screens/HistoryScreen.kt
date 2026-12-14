package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PartSourceType
import com.example.data.model.PaymentMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.TransactionSummary
import com.example.data.model.WorkshopTransaction
import com.example.data.util.formatDateTimeId
import com.example.data.util.formatRupiah
import com.example.data.util.rememberDecodedProofBitmap
import com.example.ui.components.EmptyWorkshopState
import com.example.ui.components.QuickPresetChip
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

enum class HistoryFilter(val label: String) {
    ALL("Semua"),
    PENDING("Belum Disetor"),
    SETTLED("Sudah Disetor"),
    CASH("Cash"),
    QRIS("QRIS")
}

@Composable
fun HistoryScreen(
    transactionsState: UiState<List<WorkshopTransaction>>,
    summary: TransactionSummary,
    onPrintReceipt: (WorkshopTransaction) -> Unit,
    onToggleSettlement: (WorkshopTransaction) -> Unit,
    onDeleteTransaction: (WorkshopTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var txToDelete by remember { mutableStateOf<WorkshopTransaction?>(null) }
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

    if (txToDelete != null) {
        val target = txToDelete!!
        AlertDialog(
            onDismissRequest = { txToDelete = null },
            title = { Text("Hapus Transaksi?") },
            text = {
                Text(
                    "Transaksi ${target.customerOrPlate} (${target.receiptNumber}) senilai ${formatRupiah(target.grossAmount)} akan dihapus permanen."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(target)
                        txToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_tx_btn")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { txToDelete = null }) {
                    Text("Batal")
                }
            }
        )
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
                    icon = Icons.Default.ReceiptLong,
                    title = "Gagal Memuat Riwayat",
                    subtitle = transactionsState.message
                )
            }
        }

        is UiState.Success -> {
            val allTx = transactionsState.data
            val filteredTx = remember(allTx, searchQuery, selectedFilter) {
                allTx.filter { tx ->
                    val matchesFilter = when (selectedFilter) {
                        HistoryFilter.ALL -> true
                        HistoryFilter.PENDING -> tx.settlementStatusEnum() == SettlementStatus.PENDING
                        HistoryFilter.SETTLED -> tx.settlementStatusEnum() == SettlementStatus.SETTLED
                        HistoryFilter.CASH -> tx.paymentMethodEnum() == PaymentMethod.CASH
                        HistoryFilter.QRIS -> tx.paymentMethodEnum() == PaymentMethod.QRIS
                    }
                    val q = searchQuery.trim()
                    val matchesSearch = q.isEmpty() ||
                        tx.customerOrPlate.contains(q, ignoreCase = true) ||
                        tx.serviceDescription.contains(q, ignoreCase = true) ||
                        tx.receiptNumber.contains(q, ignoreCase = true)
                    matchesFilter && matchesSearch
                }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AccumulatedBalanceSummaryCard(summary = summary)
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari plat nomor, nama, servis, atau no. resi...") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = "Cari transaksi")
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HistoryFilter.entries.forEach { filter ->
                                QuickPresetChip(
                                    label = filter.label,
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    testTag = "history_filter_${filter.name.lowercase()}"
                                )
                            }
                        }
                    }
                }

                if (filteredTx.isEmpty()) {
                    item {
                        EmptyWorkshopState(
                            icon = Icons.Default.ReceiptLong,
                            title = if (allTx.isEmpty()) "Belum Ada Transaksi" else "Tidak Ada Hasil Cocok",
                            subtitle = if (allTx.isEmpty()) {
                                "Catat transaksi pertama dari tab Input Kas untuk melihat riwayat dan saldo akumulasi."
                            } else {
                                "Coba ubah kata kunci pencarian atau pilih filter lainnya."
                            }
                        )
                    }
                } else {
                    items(filteredTx, key = { it.id.ifEmpty { it.receiptNumber } }) { tx ->
                        TransactionHistoryCard(
                            transaction = tx,
                            onViewProof = { proofTxToZoom = tx },
                            onPrintReceipt = { onPrintReceipt(tx) },
                            onToggleSettlement = { onToggleSettlement(tx) },
                            onRequestDelete = { txToDelete = tx }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun AccumulatedBalanceSummaryCard(summary: TransactionSummary) {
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Saldo Akumulasi Bengkel",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${summary.transactionCount} total transaksi tercatat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = formatRupiah(summary.totalGross),
                    style = MonoAmountLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            BoxWithConstraints {
                val twoCol = maxWidth >= 520.dp
                if (twoCol) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryMetricTile(
                            label = "Jatah Pribadi",
                            value = formatRupiah(summary.totalMyShare),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricTile(
                            label = "Partner Belum Disetor (${summary.pendingCount})",
                            value = formatRupiah(summary.partnerPendingAmount),
                            containerColor = PartnerPendingBg,
                            contentColor = PartnerPendingAmber,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricTile(
                            label = "Partner Sudah Disetor (${summary.settledCount})",
                            value = formatRupiah(summary.partnerSettledAmount),
                            containerColor = CashGreenBg,
                            contentColor = CashGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryMetricTile(
                                label = "Jatah Pribadi",
                                value = formatRupiah(summary.totalMyShare),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryMetricTile(
                                label = "Partner Belum Disetor",
                                value = formatRupiah(summary.partnerPendingAmount),
                                containerColor = PartnerPendingBg,
                                contentColor = PartnerPendingAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryMetricTile(
                                label = "Partner Sudah Disetor",
                                value = formatRupiah(summary.partnerSettledAmount),
                                containerColor = CashGreenBg,
                                contentColor = CashGreen,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryMetricTile(
                                label = "Kas Kios + Pekerja",
                                value = formatRupiah(summary.totalKioskFee + summary.totalWorkerShare),
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cash: ${formatRupiah(summary.totalCash)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CashGreen
                )
                Text(
                    text = "QRIS: ${formatRupiah(summary.totalQris)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = QrisBlue
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MonoAmountMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TransactionHistoryCard(
    transaction: WorkshopTransaction,
    onViewProof: () -> Unit,
    onPrintReceipt: () -> Unit,
    onToggleSettlement: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSettled = transaction.settlementStatusEnum() == SettlementStatus.SETTLED
    val isCash = transaction.paymentMethodEnum() == PaymentMethod.CASH
    val dateMillis = if (transaction.transactionDateMillis > 0L) {
        transaction.transactionDateMillis
    } else {
        transaction.createdAt?.toDate()?.time ?: 0L
    }
    val proofBitmap = rememberDecodedProofBitmap(transaction.proofImageBase64)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transaction.customerOrPlate,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${transaction.receiptNumber} • ${formatDateTimeId(dateMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatRupiah(transaction.grossAmount),
                        style = MonoAmountMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(
                            label = transaction.paymentMethodEnum().label,
                            containerColor = if (isCash) CashGreenBg else QrisBlueBg,
                            contentColor = if (isCash) CashGreen else QrisBlue
                        )
                        StatusBadge(
                            label = "Input: ${transaction.inputByEnum().label}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = transaction.serviceDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (transaction.serviceFee > 0L) {
                Text(
                    text = "Biaya Jasa Servis: ${formatRupiah(transaction.serviceFee)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (transaction.parts.isNotEmpty()) {
                val stockCount = transaction.parts.count { it.sourceEnum() == PartSourceType.STOCK }
                val buyCount = transaction.parts.count { it.sourceEnum() == PartSourceType.BUY_NEW }
                val partNames = transaction.parts.joinToString(", ") { part ->
                    val statusText = if (part.sourceEnum() == PartSourceType.BUY_NEW) {
                        "Beli ${formatRupiah(part.buyPrice)}"
                    } else {
                        "Stok"
                    }
                    "${part.name} (Jual ${formatRupiah(part.customerPrice)} / $statusText)"
                }
                Text(
                    text = "Part ($stockCount Stok, $buyCount Beli): $partNames",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Proof Photo Thumbnail Preview in History
            if (proofBitmap != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onViewProof)
                        .testTag("history_proof_thumb_${transaction.receiptNumber}")
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            bitmap = proofBitmap,
                            contentDescription = "Foto bukti pembayaran ${transaction.customerOrPlate}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Bukti Transaksi ${transaction.paymentMethodEnum().label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Ketuk untuk melihat foto ukuran penuh",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Perbesar bukti",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RupiahSummaryRow(
                        label = "Potongan Part Baru / Kas Kios / Pekerja",
                        amount = transaction.totalPartsCost + transaction.kioskFee + transaction.workerShare,
                        valueColor = BuyOrange
                    )
                    RupiahSummaryRow(
                        label = "Sisa Bersih",
                        amount = transaction.netProfit,
                        isBold = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Pribadi (${transaction.mySharePercent}%): ${formatRupiah(transaction.myShareAmount)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Partner (${100 - transaction.mySharePercent}%): ${formatRupiah(transaction.partnerShareAmount)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleSettlement,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isSettled) CashGreenBg else PartnerPendingBg,
                        contentColor = if (isSettled) CashGreen else PartnerPendingAmber
                    ),
                    border = BorderStroke(1.dp, if (isSettled) CashGreen else PartnerPendingAmber),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("toggle_settlement_${transaction.receiptNumber}")
                ) {
                    Icon(
                        imageVector = if (isSettled) Icons.Default.CheckCircle else Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = transaction.settlementStatusEnum().label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onPrintReceipt,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("print_history_receipt_${transaction.receiptNumber}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak Resi")
                }

                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("delete_tx_${transaction.receiptNumber}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus transaksi",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
