package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ZoomIn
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DraftPartItem
import com.example.data.model.InputBy
import com.example.data.model.PartSourceType
import com.example.data.model.PaymentMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.SplitCalculation
import com.example.data.model.TransactionDraft
import com.example.data.model.WorkshopTransaction
import com.example.data.util.ImageProofUtils
import com.example.data.util.formatRupiah
import com.example.data.util.parseDigitsOnly
import com.example.data.util.rememberDecodedProofBitmap
import com.example.ui.components.OptionToggleButton
import com.example.ui.components.QuickPresetChip
import com.example.ui.components.RupiahSummaryRow
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BuyOrange
import com.example.ui.theme.BuyOrangeBg
import com.example.ui.theme.CashGreen
import com.example.ui.theme.PartnerPendingAmber
import com.example.ui.theme.QrisBlue
import com.example.ui.theme.StockTeal
import com.example.ui.theme.StockTealBg
import com.example.ui.viewmodel.KasKakiViewModel

private val SERVICE_PRESETS = listOf(
    "Tie Rod",
    "Long Tie Rod",
    "Ball Joint",
    "Rack Steer",
    "Shockbreaker",
    "Bushing Arm",
    "Bearing Roda",
    "Link Stabilizer",
    "Karet Support",
    "Spooring & Balancing"
)

private val SERVICE_FEE_PRESETS = listOf(
    50_000L to "50rb",
    100_000L to "100rb",
    150_000L to "150rb",
    200_000L to "200rb",
    300_000L to "300rb"
)

private val GROSS_PRESETS = listOf(
    250_000L to "250rb",
    500_000L to "500rb",
    750_000L to "750rb",
    1_000_000L to "1 jt",
    1_500_000L to "1,5 jt"
)

private val KIOSK_PRESETS = listOf(
    0L to "Rp 0",
    25_000L to "25rb",
    50_000L to "50rb",
    100_000L to "100rb",
    150_000L to "150rb"
)

@Composable
fun InputTransactionScreen(
    draft: TransactionDraft,
    splitCalculation: SplitCalculation,
    isSaving: Boolean,
    lastAutoSaveLabel: String,
    viewModel: KasKakiViewModel,
    onPrintReceipt: (WorkshopTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.25f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AutoSaveHeaderBar(
                        label = lastAutoSaveLabel,
                        onReset = { viewModel.resetDraftToDefault() }
                    )
                    CustomerAndPaymentCard(draft = draft, calc = splitCalculation, viewModel = viewModel)
                    SparepartsCard(draft = draft, calc = splitCalculation, viewModel = viewModel)
                    AllocationsCard(draft = draft, viewModel = viewModel)
                    Spacer(modifier = Modifier.height(16.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SplitSummaryAndActionsCard(
                        draft = draft,
                        calc = splitCalculation,
                        isSaving = isSaving,
                        viewModel = viewModel,
                        onPrintReceipt = onPrintReceipt
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AutoSaveHeaderBar(
                    label = lastAutoSaveLabel,
                    onReset = { viewModel.resetDraftToDefault() }
                )
                CustomerAndPaymentCard(draft = draft, calc = splitCalculation, viewModel = viewModel)
                SparepartsCard(draft = draft, calc = splitCalculation, viewModel = viewModel)
                AllocationsCard(draft = draft, viewModel = viewModel)
                SplitSummaryAndActionsCard(
                    draft = draft,
                    calc = splitCalculation,
                    isSaving = isSaving,
                    viewModel = viewModel,
                    onPrintReceipt = onPrintReceipt
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun AutoSaveHeaderBar(
    label: String,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        StatusBadge(
            label = label,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
        TextButton(
            onClick = onReset,
            modifier = Modifier.testTag("reset_draft_btn")
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reset Draf")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerAndPaymentCard(
    draft: TransactionDraft,
    calc: SplitCalculation,
    viewModel: KasKakiViewModel
) {
    val context = LocalContext.current
    var pendingCameraUriStr by rememberSaveable { mutableStateOf<String?>(null) }
    val isProcessingPhoto by viewModel.isProcessingProofImage.collectAsStateWithLifecycle()
    var showZoomDialog by remember { mutableStateOf(false) }

    val proofBitmap = rememberDecodedProofBitmap(draft.proofImageBase64)

    fun handlePickedUri(uri: Uri) {
        viewModel.processProofImageUri(context, uri)
    }

    val legacyGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            handlePickedUri(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handlePickedUri(uri)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (success && uri != null) {
            handlePickedUri(uri)
        } else if (success) {
            viewModel.showFeedbackMessage("Foto kamera tidak ditemukan, silakan coba ulangi.")
        }
        pendingCameraUriStr = null
    }

    fun launchCameraCapture() {
        runCatching {
            val uri = ImageProofUtils.createCameraProofUri(context)
            pendingCameraUriStr = uri.toString()
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            pendingCameraUriStr = null
            viewModel.showFeedbackMessage(
                err.localizedMessage ?: "Tidak dapat membuka aplikasi kamera pada perangkat ini."
            )
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            viewModel.showFeedbackMessage("Izin kamera ditolak. Anda masih bisa memilih foto dari galeri.")
        }
    }

    if (showZoomDialog && proofBitmap != null) {
        ProofImageZoomDialog(
            bitmap = proofBitmap,
            title = "Pratinjau Bukti Pembayaran",
            onDismiss = { showZoomDialog = false }
        )
    }

    SectionCard(
        title = "1. Transaksi, Jasa & Bukti Bayar",
        subtitle = "Plat mobil, biaya jasa, total dana masuk & foto bukti Cash/QRIS",
        icon = Icons.Default.DirectionsCar
    ) {
        OutlinedTextField(
            value = draft.customerOrPlate,
            onValueChange = viewModel::updateCustomerOrPlate,
            label = { Text("Plat Nomor / Nama Customer") },
            placeholder = { Text("Contoh: B 1234 XYZ / Pak Andi") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("plate_customer_input")
        )

        OutlinedTextField(
            value = draft.serviceDescription,
            onValueChange = viewModel::updateServiceDescription,
            label = { Text("Jenis Pekerjaan / Servis Kaki-Kaki") },
            placeholder = { Text("Contoh: Ganti Ball Joint, Tie Rod & Spooring") },
            minLines = 2,
            maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("service_desc_input")
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Tambah Cepat Jenis Servis:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SERVICE_PRESETS.forEach { preset ->
                    QuickPresetChip(
                        label = "+ $preset",
                        selected = draft.serviceDescription.contains(preset, ignoreCase = true),
                        onClick = { viewModel.appendServicePreset(preset) }
                    )
                }
            }
        }

        // Biaya Jasa Input
        OutlinedTextField(
            value = draft.serviceFeeText,
            onValueChange = viewModel::updateServiceFeeText,
            label = { Text("Biaya Jasa Servis (Rp)") },
            placeholder = { Text("0") },
            prefix = { Text("Rp ", fontWeight = FontWeight.Bold) },
            suffix = {
                val parsed = parseDigitsOnly(draft.serviceFeeText)
                if (parsed > 0L) {
                    Text(
                        text = formatRupiah(parsed),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("service_fee_input")
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SERVICE_FEE_PRESETS.forEach { (amount, label) ->
                QuickPresetChip(
                    label = "Jasa $label",
                    selected = parseDigitsOnly(draft.serviceFeeText) == amount,
                    onClick = { viewModel.setServiceFeePreset(amount) }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Dana Masuk Customer + Auto-sync indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(
                label = if (draft.autoSyncGross) {
                    "Otomatis = Part Customer + Jasa"
                } else {
                    "Nominal Dana Masuk Manual"
                },
                containerColor = if (draft.autoSyncGross) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (draft.autoSyncGross) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
            if (!draft.autoSyncGross && calc.calculatedItemizedTotal > 0L) {
                TextButton(
                    onClick = viewModel::resyncGrossFromItems,
                    modifier = Modifier.testTag("resync_gross_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Samakan (${formatRupiah(calc.calculatedItemizedTotal)})")
                }
            }
        }

        OutlinedTextField(
            value = draft.grossAmountText,
            onValueChange = viewModel::updateGrossAmountText,
            label = { Text("Total Dana Masuk dari Customer (Rp)") },
            placeholder = { Text("0") },
            prefix = { Text("Rp ", fontWeight = FontWeight.Bold) },
            suffix = {
                val parsed = parseDigitsOnly(draft.grossAmountText)
                if (parsed > 0L) {
                    Text(
                        text = formatRupiah(parsed),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            supportingText = {
                if (calc.calculatedItemizedTotal > 0L) {
                    Text(
                        "Total Part Customer (${formatRupiah(calc.totalCustomerPartsPrice)}) + Biaya Jasa (${formatRupiah(calc.serviceFee)}) = ${formatRupiah(calc.calculatedItemizedTotal)}"
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gross_amount_input")
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GROSS_PRESETS.forEach { (amount, label) ->
                QuickPresetChip(
                    label = label,
                    selected = parseDigitsOnly(draft.grossAmountText) == amount,
                    onClick = { viewModel.updateGrossAmountText(amount.toString()) }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Metode Bayar Customer",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OptionToggleButton(
                    label = "Cash",
                    icon = Icons.Default.Payments,
                    selected = draft.paymentMethod == PaymentMethod.CASH,
                    selectedContainerColor = CashGreen,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = { viewModel.selectPaymentMethod(PaymentMethod.CASH) },
                    modifier = Modifier.weight(1f),
                    testTag = "payment_cash_btn"
                )
                OptionToggleButton(
                    label = "QRIS",
                    icon = Icons.Default.QrCode2,
                    selected = draft.paymentMethod == PaymentMethod.QRIS,
                    selectedContainerColor = QrisBlue,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = { viewModel.selectPaymentMethod(PaymentMethod.QRIS) },
                    modifier = Modifier.weight(1f),
                    testTag = "payment_qris_btn"
                )
            }
        }

        // Bukti Transaksi Foto (Kamera / Galeri)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Bukti Transaksi (${draft.paymentMethod.label})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ambil foto uang Cash / bukti transfer QRIS untuk transparansi dengan partner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val hasCamPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCamPerm) {
                                launchCameraCapture()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = !isProcessingPhoto,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("capture_proof_camera_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kamera")
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }.onFailure {
                                runCatching {
                                    legacyGalleryLauncher.launch("image/*")
                                }.onFailure { err ->
                                    viewModel.showFeedbackMessage(
                                        err.localizedMessage ?: "Tidak dapat membuka galeri gambar."
                                    )
                                }
                            }
                        },
                        enabled = !isProcessingPhoto,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_proof_gallery_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galeri")
                    }
                }

                if (isProcessingPhoto) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Memproses gambar bukti...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (proofBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { showZoomDialog = true }
                            .testTag("draft_proof_preview")
                    ) {
                        Image(
                            bitmap = proofBitmap,
                            contentDescription = "Pratinjau foto bukti transaksi",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomIn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Ketuk untuk perbesar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            IconButton(
                                onClick = viewModel::clearProofImage,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("remove_proof_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Hapus foto bukti",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Diinput Oleh",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OptionToggleButton(
                    label = "Saya",
                    icon = Icons.Default.Person,
                    selected = draft.inputBy == InputBy.SAYA,
                    onClick = { viewModel.selectInputBy(InputBy.SAYA) },
                    modifier = Modifier.weight(1f),
                    testTag = "input_by_saya_btn"
                )
                OptionToggleButton(
                    label = "Partner",
                    icon = Icons.Default.Handshake,
                    selected = draft.inputBy == InputBy.PARTNER,
                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                    selectedContentColor = MaterialTheme.colorScheme.onSecondary,
                    onClick = { viewModel.selectInputBy(InputBy.PARTNER) },
                    modifier = Modifier.weight(1f),
                    testTag = "input_by_partner_btn"
                )
            }
        }
    }
}

@Composable
fun ProofImageZoomDialog(
    bitmap: androidx.compose.ui.graphics.ImageBitmap,
    title: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface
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
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup foto")
                    }
                }
                Image(
                    bitmap = bitmap,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            }
        }
    }
}

@Composable
private fun SparepartsCard(
    draft: TransactionDraft,
    calc: SplitCalculation,
    viewModel: KasKakiViewModel
) {
    SectionCard(
        title = "2. Daftar Sparepart & Harga",
        subtitle = "Isi harga jual ke customer (tampil di resi) & status modal part internal",
        icon = Icons.Default.Build,
        trailing = {
            OutlinedButton(
                onClick = viewModel::addPartRow,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.testTag("add_part_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah item sparepart",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tambah Part")
            }
        }
    ) {
        draft.parts.forEachIndexed { index, part ->
            PartItemRow(
                index = index,
                part = part,
                canDelete = draft.parts.size > 1,
                onNameChange = { viewModel.updatePartName(part.localId, it) },
                onCustomerPriceChange = { viewModel.updatePartCustomerPrice(part.localId, it) },
                onSourceChange = { viewModel.updatePartSource(part.localId, it) },
                onBuyPriceChange = { viewModel.updatePartBuyPrice(part.localId, it) },
                onDelete = { viewModel.removePartRow(part.localId) }
            )
        }

        // Totals Banner: Customer Part Billing vs Internal Buy Cost
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total Biaya Part Customer (Resi)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatRupiah(calc.totalCustomerPartsPrice),
                    style = com.example.ui.theme.MonoAmountMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Surface(
            color = if (calc.totalPartsCost > 0L) BuyOrangeBg else StockTealBg,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Potongan Beli Part Internal (${draft.parts.count { it.sourceType == PartSourceType.BUY_NEW }} Beli Baru)",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (calc.totalPartsCost > 0L) BuyOrange else StockTeal,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatRupiah(calc.totalPartsCost),
                    style = com.example.ui.theme.MonoAmountMedium,
                    color = if (calc.totalPartsCost > 0L) BuyOrange else StockTeal
                )
            }
        }
    }
}

@Composable
private fun PartItemRow(
    index: Int,
    part: DraftPartItem,
    canDelete: Boolean,
    onNameChange: (String) -> Unit,
    onCustomerPriceChange: (String) -> Unit,
    onSourceChange: (PartSourceType) -> Unit,
    onBuyPriceChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Sparepart #${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("remove_part_btn_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus sparepart #${index + 1}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = part.name,
                onValueChange = onNameChange,
                label = { Text("Nama / Jenis Part") },
                placeholder = { Text("Contoh: Ball Joint Kiri / Bushing Arm") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("part_name_input_$index")
            )

            OutlinedTextField(
                value = part.customerPriceText,
                onValueChange = onCustomerPriceChange,
                label = { Text("Harga Jual ke Customer / Resi (Rp)") },
                placeholder = { Text("0") },
                prefix = { Text("Rp ", fontWeight = FontWeight.Bold) },
                suffix = {
                    val parsed = parseDigitsOnly(part.customerPriceText)
                    if (parsed > 0L) {
                        Text(
                            text = formatRupiah(parsed),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("part_customer_price_input_$index")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Status Pengadaan Part (Internal):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OptionToggleButton(
                        label = "Stok Ada (Rp 0)",
                        icon = Icons.Default.Inventory2,
                        selected = part.sourceType == PartSourceType.STOCK,
                        selectedContainerColor = StockTeal,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = { onSourceChange(PartSourceType.STOCK) },
                        modifier = Modifier.weight(1f),
                        testTag = "part_stock_btn_$index"
                    )
                    OptionToggleButton(
                        label = "Beli Baru",
                        icon = Icons.Default.ShoppingCart,
                        selected = part.sourceType == PartSourceType.BUY_NEW,
                        selectedContainerColor = BuyOrange,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = { onSourceChange(PartSourceType.BUY_NEW) },
                        modifier = Modifier.weight(1f),
                        testTag = "part_buy_btn_$index"
                    )
                }
            }

            AnimatedVisibility(visible = part.sourceType == PartSourceType.BUY_NEW) {
                OutlinedTextField(
                    value = part.buyPriceText,
                    onValueChange = onBuyPriceChange,
                    label = { Text("Harga Beli Part Internal (Rp)") },
                    placeholder = { Text("0") },
                    prefix = { Text("Rp ", fontWeight = FontWeight.Bold) },
                    suffix = {
                        val parsed = parseDigitsOnly(part.buyPriceText)
                        if (parsed > 0L) {
                            Text(
                                text = formatRupiah(parsed),
                                style = MaterialTheme.typography.labelSmall,
                                color = BuyOrange
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("part_price_input_$index")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllocationsCard(
    draft: TransactionDraft,
    viewModel: KasKakiViewModel
) {
    SectionCard(
        title = "3. Kas Kios & Bagian Pekerja",
        subtitle = "Alokasi kas bayar kios dan upah pekerja/karyawan",
        icon = Icons.Default.Engineering
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Kas Bayar Kios",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KIOSK_PRESETS.forEach { (amount, label) ->
                    QuickPresetChip(
                        label = label,
                        selected = parseDigitsOnly(draft.kioskFeeText) == amount,
                        onClick = { viewModel.setKioskFeePreset(amount) },
                        testTag = "kiosk_preset_$amount"
                    )
                }
            }

            OutlinedTextField(
                value = draft.kioskFeeText,
                onValueChange = viewModel::updateKioskFeeText,
                label = { Text("Nominal Kas Kios (Rp)") },
                prefix = { Text("Rp ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("kiosk_fee_input")
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Engineering,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Bagian / Upah Pekerja",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(
                    onClick = viewModel::resetWorkerShare,
                    modifier = Modifier.testTag("worker_reset_btn")
                ) {
                    Text("Reset / Rp 0")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickPresetChip(
                    label = "+10rb",
                    onClick = { viewModel.addWorkerShareIncrement(10_000L) },
                    testTag = "worker_plus_10k"
                )
                QuickPresetChip(
                    label = "+25rb",
                    onClick = { viewModel.addWorkerShareIncrement(25_000L) },
                    testTag = "worker_plus_25k"
                )
                QuickPresetChip(
                    label = "+50rb",
                    onClick = { viewModel.addWorkerShareIncrement(50_000L) },
                    testTag = "worker_plus_50k"
                )
                QuickPresetChip(
                    label = "+100rb",
                    onClick = { viewModel.addWorkerShareIncrement(100_000L) },
                    testTag = "worker_plus_100k"
                )
            }

            OutlinedTextField(
                value = draft.workerShareText,
                onValueChange = viewModel::updateWorkerShareText,
                label = { Text("Nominal Bagian Pekerja (Rp)") },
                prefix = { Text("Rp ", fontWeight = FontWeight.Bold) },
                suffix = {
                    val parsed = parseDigitsOnly(draft.workerShareText)
                    if (parsed > 0L) {
                        Text(
                            text = formatRupiah(parsed),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("worker_share_input")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SplitSummaryAndActionsCard(
    draft: TransactionDraft,
    calc: SplitCalculation,
    isSaving: Boolean,
    viewModel: KasKakiViewModel,
    onPrintReceipt: (WorkshopTransaction) -> Unit
) {
    var showManualPercent by remember { mutableStateOf(false) }
    val splitPresets = listOf(50, 60, 70, 40)

    SectionCard(
        title = "4. Hitungan & Pembagian Hasil",
        subtitle = "Sisa bersih dibagi menjadi Jatah Pribadi & Setoran Partner",
        icon = Icons.Default.AccountBalanceWallet
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RupiahSummaryRow(
                    label = "Dana Masuk Customer",
                    amount = calc.grossAmount
                )
                RupiahSummaryRow(
                    label = "Potongan Beli Part Baru (Internal)",
                    amount = calc.totalPartsCost,
                    prefixSign = "- ",
                    valueColor = BuyOrange
                )
                RupiahSummaryRow(
                    label = "Kas Bayar Kios",
                    amount = calc.kioskFee,
                    prefixSign = "- ",
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RupiahSummaryRow(
                    label = "Bagian / Upah Pekerja",
                    amount = calc.workerShare,
                    prefixSign = "- ",
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sisa Bersih",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formatRupiah(calc.netProfit),
                        style = com.example.ui.theme.MonoAmountLarge,
                        color = if (calc.netProfit >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Rasio Pembagian (Saya : Partner)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                splitPresets.forEach { pct ->
                    QuickPresetChip(
                        label = "$pct : ${100 - pct}",
                        selected = !showManualPercent && draft.mySharePercent == pct,
                        onClick = {
                            showManualPercent = false
                            viewModel.setMySharePercent(pct)
                        },
                        testTag = "split_preset_$pct"
                    )
                }
                QuickPresetChip(
                    label = "Manual (${draft.mySharePercent}%)",
                    selected = showManualPercent || draft.mySharePercent !in splitPresets,
                    onClick = { showManualPercent = !showManualPercent },
                    testTag = "split_manual_btn"
                )
            }

            AnimatedVisibility(visible = showManualPercent || draft.mySharePercent !in splitPresets) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Saya: ${draft.mySharePercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Partner: ${100 - draft.mySharePercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Slider(
                        value = draft.mySharePercent.toFloat(),
                        onValueChange = { viewModel.setMySharePercent(it.toInt()) },
                        valueRange = 0f..100f,
                        steps = 19
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Jatah Pribadi (${calc.mySharePercent}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatRupiah(calc.myShareAmount),
                        style = com.example.ui.theme.MonoAmountMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Card(
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Setoran Partner (${calc.partnerSharePercent}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatRupiah(calc.partnerShareAmount),
                        style = com.example.ui.theme.MonoAmountMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Status Setoran Partner",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OptionToggleButton(
                    label = "Belum Disetor",
                    icon = Icons.Default.Schedule,
                    selected = draft.settlementStatus == SettlementStatus.PENDING,
                    selectedContainerColor = PartnerPendingAmber,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = { viewModel.selectDraftSettlementStatus(SettlementStatus.PENDING) },
                    modifier = Modifier.weight(1f),
                    testTag = "draft_status_pending_btn"
                )
                OptionToggleButton(
                    label = "Sudah Disetor",
                    icon = Icons.Default.CheckCircle,
                    selected = draft.settlementStatus == SettlementStatus.SETTLED,
                    selectedContainerColor = CashGreen,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = { viewModel.selectDraftSettlementStatus(SettlementStatus.SETTLED) },
                    modifier = Modifier.weight(1f),
                    testTag = "draft_status_settled_btn"
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { viewModel.saveTransaction(andPrintReceipt = false) },
                enabled = !isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_transaction_btn")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Menyimpan...")
                } else {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan Transaksi", style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = {
                    viewModel.saveTransaction(
                        andPrintReceipt = true,
                        onReadyToPrint = onPrintReceipt
                    )
                },
                enabled = !isSaving,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_and_print_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Print,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Simpan & Cetak Resi Customer", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
