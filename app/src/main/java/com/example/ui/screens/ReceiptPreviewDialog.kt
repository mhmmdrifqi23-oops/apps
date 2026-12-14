package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.WorkshopProfile
import com.example.data.model.WorkshopTransaction
import com.example.data.util.formatDateTimeId
import com.example.data.util.formatRupiah
import com.example.ui.print.ReceiptPdfPrinter
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountSmall

@Composable
fun ReceiptPreviewDialog(
    transaction: WorkshopTransaction,
    profile: WorkshopProfile,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val res = ReceiptPdfPrinter.writeReceiptPdfToUri(context, uri, transaction, profile)
            if (res.isSuccess) {
                Toast.makeText(context, "Resi PDF berhasil disimpan.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(
                    context,
                    res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan file PDF.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val itemizedPartsTotal = transaction.parts.sumOf { it.customerPrice }
    val itemizedTotal = itemizedPartsTotal + transaction.serviceFee
    val adjustment = transaction.grossAmount - itemizedTotal

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Pratinjau Resi Hitam-Putih",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Rincian sparepart & jasa siap cetak atau simpan PDF",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_receipt_dialog_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup pratinjau resi"
                        )
                    }
                }

                // Pure Black & White Customer Receipt Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .border(1.dp, Color.Black)
                        .padding(18.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = profile.workshopName.ifBlank { "Bengkel Kaki-Kaki KasKaki" },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            if (profile.workshopAddress.isNotBlank()) {
                                Text(
                                    text = profile.workshopAddress,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF222222),
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (profile.workshopPhone.isNotBlank()) {
                                Text(
                                    text = "Telp / WA: ${profile.workshopPhone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF222222),
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "RESI PEMBAYARAN SERVIS",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        HorizontalDivider(thickness = 1.dp, color = Color.Black)

                        ReceiptInfoRowBw("No. Transaksi", transaction.receiptNumber)
                        val dateMillis = if (transaction.transactionDateMillis > 0L) {
                            transaction.transactionDateMillis
                        } else {
                            transaction.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        }
                        ReceiptInfoRowBw("Tanggal", formatDateTimeId(dateMillis))
                        ReceiptInfoRowBw("Metode Bayar", transaction.paymentMethodEnum().label)

                        HorizontalDivider(color = Color(0xFF555555))

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Plat Mobil / Customer",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF444444)
                            )
                            Text(
                                text = transaction.customerOrPlate,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Detail Pekerjaan Servis",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF444444)
                            )
                            Text(
                                text = transaction.serviceDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Black
                            )
                        }

                        HorizontalDivider(color = Color(0xFF555555))

                        // Rincian Sparepart & Jasa
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "RINCIAN BIAYA",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "HARGA",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        transaction.parts.forEachIndexed { idx, part ->
                            ReceiptItemRowBw(
                                label = "• ${part.name.ifBlank { "Sparepart #${idx + 1}" }}",
                                amountText = formatRupiah(part.customerPrice)
                            )
                        }

                        ReceiptItemRowBw(
                            label = "• Biaya Jasa Servis",
                            amountText = formatRupiah(transaction.serviceFee)
                        )

                        if (itemizedTotal > 0L && adjustment != 0L) {
                            ReceiptItemRowBw(
                                label = if (adjustment < 0L) "• Diskon / Potongan" else "• Biaya Tambahan / Pembulatan",
                                amountText = formatRupiah(adjustment)
                            )
                        }

                        HorizontalDivider(thickness = 1.dp, color = Color.Black)

                        // Total Bayar Box (Pure B&W)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.Black)
                                .background(Color.White)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "TOTAL BAYAR",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "STATUS: LUNAS (${transaction.paymentMethodEnum().label})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = formatRupiah(transaction.grossAmount),
                                    style = MonoAmountLarge,
                                    color = Color.Black
                                )
                            }
                        }

                        Text(
                            text = "Terima kasih atas kepercayaan Anda.\nSimpan resi ini sebagai bukti pembayaran servis yang sah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF444444),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Internal Privacy Reminder
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.small
                        )
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Privasi terjaga: status Stok/Beli Baru, harga beli internal, kas kios, upah pekerja & bagi hasil partner otomatis disembunyikan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val fileName = "Resi_${transaction.receiptNumber}.pdf"
                            savePdfLauncher.launch(fileName)
                        },
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_pdf_receipt_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan PDF")
                    }

                    Button(
                        onClick = {
                            ReceiptPdfPrinter.printReceipt(context, transaction, profile)
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_receipt_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak / PDF")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptInfoRowBw(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF444444)
        )
        Text(
            text = value,
            style = MonoAmountSmall,
            color = Color.Black,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ReceiptItemRowBw(label: String, amountText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Black,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Text(
            text = amountText,
            style = MonoAmountSmall,
            color = Color.Black,
            fontWeight = FontWeight.Bold
        )
    }
}
