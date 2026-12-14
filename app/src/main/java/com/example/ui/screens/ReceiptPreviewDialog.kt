package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.theme.CashGreen
import com.example.ui.theme.CashGreenBg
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
                // Dialog Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Pratinjau Resi Customer",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Siap cetak ke printer atau simpan PDF",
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

                // Clean Customer-Only Receipt Card (White paper look)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = profile.workshopName.ifBlank { "Bengkel Kaki-Kaki KasKaki" },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFF0F172A),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            if (profile.workshopAddress.isNotBlank()) {
                                Text(
                                    text = profile.workshopAddress,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF475569),
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (profile.workshopPhone.isNotBlank()) {
                                Text(
                                    text = "Telp / WA: ${profile.workshopPhone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF475569),
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "RESI PEMBAYARAN SERVIS",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFD95306),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        HorizontalDivider(color = Color(0xFFE2E8F0))

                        ReceiptInfoRow("No. Transaksi", transaction.receiptNumber)
                        val dateMillis = if (transaction.transactionDateMillis > 0L) {
                            transaction.transactionDateMillis
                        } else {
                            transaction.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        }
                        ReceiptInfoRow("Tanggal", formatDateTimeId(dateMillis))
                        ReceiptInfoRow("Metode Bayar", transaction.paymentMethodEnum().label)

                        HorizontalDivider(color = Color(0xFFE2E8F0))

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Plat Mobil / Customer",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B)
                            )
                            Text(
                                text = transaction.customerOrPlate,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFF0F172A),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Detail Pekerjaan Servis",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B)
                            )
                            Text(
                                text = transaction.serviceDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF0F172A)
                            )
                        }

                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "TOTAL BAYAR",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(0xFF0F172A),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        color = CashGreenBg,
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = "LUNAS (${transaction.paymentMethodEnum().label})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CashGreen,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = formatRupiah(transaction.grossAmount),
                                    style = MonoAmountLarge,
                                    color = Color(0xFFD95306)
                                )
                            }
                        }

                        Text(
                            text = "Terima kasih atas kepercayaan Anda.\nSimpan resi ini sebagai bukti pembayaran servis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B),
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
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            shape = MaterialTheme.shapes.small
                        )
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Privasi terjaga: harga beli part, kas kios, upah pekerja & bagi hasil partner otomatis disembunyikan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                // Print & Save PDF Actions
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
private fun ReceiptInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF64748B)
        )
        Text(
            text = value,
            style = MonoAmountSmall,
            color = Color(0xFF0F172A),
            fontWeight = FontWeight.SemiBold
        )
    }
}
