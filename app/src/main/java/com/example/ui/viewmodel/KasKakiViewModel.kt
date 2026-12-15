package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DraftPartItem
import com.example.data.model.InputBy
import com.example.data.model.PartItem
import com.example.data.model.PartSourceType
import com.example.data.model.PaymentMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.SplitCalculation
import com.example.data.model.TransactionDraft
import com.example.data.model.TransactionSummary
import com.example.data.model.WeeklyRecap
import com.example.data.model.WorkshopProfile
import com.example.data.model.WorkshopTransaction
import com.example.data.repository.DraftPreferencesRepository
import com.example.data.repository.WorkshopRepository
import com.example.data.util.ImageProofUtils
import com.example.data.util.calculateWorkshopSplit
import com.example.data.util.generateReceiptNumber
import com.example.data.util.groupTransactionsByWeek
import com.example.data.util.parseDigitsOnly
import com.example.data.util.summarizeTransactions
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class KasKakiViewModel(
    private val repository: WorkshopRepository,
    private val draftRepository: DraftPreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    private var partCounter = 1
    private var autoSaveJob: Job? = null

    val transactionsState: StateFlow<UiState<List<WorkshopTransaction>>> =
        repository.observeTransactions(currentUserId)
            .map<List<WorkshopTransaction>, UiState<List<WorkshopTransaction>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Gagal memuat transaksi", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat riwayat transaksi."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<WorkshopProfile> =
        repository.observeProfile(currentUserId)
            .map { it ?: WorkshopProfile(userId = currentUserId) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Gagal memuat profil bengkel", firestoreError ?: error)
                emit(WorkshopProfile(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = WorkshopProfile(userId = currentUserId)
            )

    val allTimeSummary: StateFlow<TransactionSummary> =
        transactionsState.map { state ->
            when (state) {
                is UiState.Success -> summarizeTransactions(state.data)
                else -> TransactionSummary()
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = TransactionSummary()
        )

    val weeklyRecaps: StateFlow<List<WeeklyRecap>> =
        transactionsState.map { state ->
            when (state) {
                is UiState.Success -> groupTransactionsByWeek(state.data)
                else -> emptyList()
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private val _draft = MutableStateFlow(TransactionDraft())
    val draft: StateFlow<TransactionDraft> = _draft.asStateFlow()

    val splitCalculation: StateFlow<SplitCalculation> =
        _draft.map { d ->
            val totalCustomerParts = d.parts.sumOf { it.parsedCustomerPrice() }
            val serviceFee = parseDigitsOnly(d.serviceFeeText)
            val gross = parseDigitsOnly(d.grossAmountText)
            val totalPartsCost = d.parts.sumOf { it.parsedBuyPrice() }
            val kiosk = parseDigitsOnly(d.kioskFeeText)
            val worker = parseDigitsOnly(d.workerShareText)
            calculateWorkshopSplit(
                totalCustomerPartsPrice = totalCustomerParts,
                serviceFee = serviceFee,
                grossAmount = gross,
                totalPartsCost = totalPartsCost,
                kioskFee = kiosk,
                workerShare = worker,
                mySharePercent = d.mySharePercent
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = SplitCalculation(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 50, 50, 0L, 0L)
        )

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isProcessingProofImage = MutableStateFlow(false)
    val isProcessingProofImage: StateFlow<Boolean> = _isProcessingProofImage.asStateFlow()

    private val _lastAutoSaveLabel = MutableStateFlow("Draf siap")
    val lastAutoSaveLabel: StateFlow<String> = _lastAutoSaveLabel.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val savedDraft = draftRepository.loadDraft(currentUserId)
            if (savedDraft != null) {
                partCounter = (savedDraft.parts.size + 1).coerceAtLeast(2)
                _draft.value = savedDraft
                _lastAutoSaveLabel.value = "Draf dipulihkan otomatis"
            }
        }
    }

    private fun applyAutoSyncIfNeeded(draft: TransactionDraft): TransactionDraft {
        if (!draft.autoSyncGross) return draft
        val itemizedTotal = draft.parts.sumOf { it.parsedCustomerPrice() } + parseDigitsOnly(draft.serviceFeeText)
        return draft.copy(
            grossAmountText = if (itemizedTotal > 0L) itemizedTotal.toString() else ""
        )
    }

    private fun mutateDraft(transform: (TransactionDraft) -> TransactionDraft) {
        _draft.update { current -> transform(current) }
        _lastAutoSaveLabel.value = "Menyimpan draf..."
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(250L)
            draftRepository.saveDraft(currentUserId, _draft.value)
            _lastAutoSaveLabel.value = "Draf tersimpan otomatis"
        }
    }

    fun updateCustomerOrPlate(value: String) {
        mutateDraft { it.copy(customerOrPlate = value.take(80)) }
    }

    fun updateServiceDescription(value: String) {
        mutateDraft { it.copy(serviceDescription = value.take(240)) }
    }

    fun appendServicePreset(preset: String) {
        mutateDraft { current ->
            val trimmed = current.serviceDescription.trim()
            val updated = when {
                trimmed.isEmpty() -> preset
                trimmed.contains(preset, ignoreCase = true) -> trimmed
                else -> "$trimmed, $preset"
            }
            current.copy(serviceDescription = updated.take(240))
        }
    }

    fun updateServiceFeeText(value: String) {
        val digits = value.filter { it.isDigit() }.take(10)
        mutateDraft { current ->
            applyAutoSyncIfNeeded(current.copy(serviceFeeText = digits))
        }
    }

    fun setServiceFeePreset(amount: Long) {
        mutateDraft { current ->
            applyAutoSyncIfNeeded(current.copy(serviceFeeText = if (amount > 0L) amount.toString() else ""))
        }
    }

    fun updateGrossAmountText(value: String) {
        val digits = value.filter { it.isDigit() }.take(10)
        mutateDraft { current ->
            val itemized = current.parts.sumOf { it.parsedCustomerPrice() } + parseDigitsOnly(current.serviceFeeText)
            val typed = parseDigitsOnly(digits)
            val shouldKeepAuto = itemized == 0L && typed == 0L
            current.copy(
                grossAmountText = digits,
                autoSyncGross = shouldKeepAuto
            )
        }
    }

    fun resyncGrossFromItems() {
        mutateDraft { current ->
            val itemized = current.parts.sumOf { it.parsedCustomerPrice() } + parseDigitsOnly(current.serviceFeeText)
            current.copy(
                autoSyncGross = true,
                grossAmountText = if (itemized > 0L) itemized.toString() else ""
            )
        }
    }

    fun selectPaymentMethod(method: PaymentMethod) {
        mutateDraft { it.copy(paymentMethod = method) }
    }

    fun selectInputBy(inputBy: InputBy) {
        mutateDraft { it.copy(inputBy = inputBy) }
    }

    fun setProofImageBase64(base64: String) {
        mutateDraft { it.copy(proofImageBase64 = base64) }
    }

    fun processProofImageUri(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _isProcessingProofImage.value = true
            ImageProofUtils.compressUriToBase64(appContext, uri)
                .onSuccess { base64 ->
                    setProofImageBase64(base64)
                    _feedbackMessage.value = "Foto bukti transaksi berhasil dilampirkan."
                }
                .onFailure { err ->
                    Log.e(TAG, "Gagal memproses foto bukti dari URI: $uri", err)
                    _feedbackMessage.value = err.localizedMessage ?: "Gagal memproses foto bukti."
                }
            _isProcessingProofImage.value = false
        }
    }

    fun clearProofImage() {
        mutateDraft { it.copy(proofImageBase64 = "") }
    }

    fun showFeedbackMessage(message: String) {
        _feedbackMessage.value = message
    }

    fun addPartRow() {
        mutateDraft { current ->
            if (current.parts.size >= 25) {
                _feedbackMessage.value = "Maksimal 25 item sparepart per transaksi."
                return@mutateDraft current
            }
            partCounter++
            val newId = "part_${System.currentTimeMillis()}_$partCounter"
            current.copy(parts = current.parts + DraftPartItem(localId = newId))
        }
    }

    fun removePartRow(localId: String) {
        mutateDraft { current ->
            val remaining = current.parts.filterNot { it.localId == localId }
            val next = current.copy(
                parts = if (remaining.isEmpty()) {
                    partCounter++
                    listOf(DraftPartItem(localId = "part_${System.currentTimeMillis()}_$partCounter"))
                } else {
                    remaining
                }
            )
            applyAutoSyncIfNeeded(next)
        }
    }

    fun updatePartName(localId: String, name: String) {
        mutateDraft { current ->
            current.copy(
                parts = current.parts.map { item ->
                    if (item.localId == localId) item.copy(name = name.take(80)) else item
                }
            )
        }
    }

    fun updatePartSource(localId: String, sourceType: PartSourceType) {
        mutateDraft { current ->
            current.copy(
                parts = current.parts.map { item ->
                    if (item.localId == localId) {
                        item.copy(
                            sourceType = sourceType,
                            buyPriceText = if (sourceType == PartSourceType.STOCK) "" else item.buyPriceText
                        )
                    } else {
                        item
                    }
                }
            )
        }
    }

    fun updatePartBuyPrice(localId: String, value: String) {
        val digits = value.filter { it.isDigit() }.take(10)
        mutateDraft { current ->
            current.copy(
                parts = current.parts.map { item ->
                    if (item.localId == localId) item.copy(buyPriceText = digits) else item
                }
            )
        }
    }

    fun updatePartCustomerPrice(localId: String, value: String) {
        val digits = value.filter { it.isDigit() }.take(10)
        mutateDraft { current ->
            val updated = current.copy(
                parts = current.parts.map { item ->
                    if (item.localId == localId) item.copy(customerPriceText = digits) else item
                }
            )
            applyAutoSyncIfNeeded(updated)
        }
    }

    fun updateKioskFeeText(value: String) {
        val digits = value.filter { it.isDigit() }.take(10)
        mutateDraft { it.copy(kioskFeeText = digits) }
    }

    fun setKioskFeePreset(amount: Long) {
        mutateDraft { it.copy(kioskFeeText = amount.toString()) }
    }

    fun updateWorkerShareText(value: String) {
        val digits = value.filter { it.isDigit() }.take(10)
        mutateDraft { it.copy(workerShareText = digits) }
    }

    fun addWorkerShareIncrement(delta: Long) {
        mutateDraft { current ->
            val currentVal = parseDigitsOnly(current.workerShareText)
            val updated = (currentVal + delta).coerceIn(0L, 1_000_000_000L)
            current.copy(workerShareText = updated.toString())
        }
    }

    fun resetWorkerShare() {
        mutateDraft { it.copy(workerShareText = "0") }
    }

    fun setMySharePercent(percent: Int) {
        mutateDraft { it.copy(mySharePercent = percent.coerceIn(0, 100)) }
    }

    fun selectDraftSettlementStatus(status: SettlementStatus) {
        mutateDraft { it.copy(settlementStatus = status) }
    }

    fun resetDraftToDefault() {
        val defaultSplit = profileState.value.defaultMySharePercent.toInt().coerceIn(0, 100)
        partCounter++
        _draft.value = TransactionDraft(
            parts = listOf(DraftPartItem(localId = "part_${System.currentTimeMillis()}_$partCounter")),
            mySharePercent = defaultSplit
        )
        viewModelScope.launch {
            draftRepository.clearDraft(currentUserId)
            _lastAutoSaveLabel.value = "Formulir direset"
        }
    }

    fun saveTransaction(andPrintReceipt: Boolean = false, onReadyToPrint: (WorkshopTransaction) -> Unit = {}) {
        val currentDraft = _draft.value
        val plate = currentDraft.customerOrPlate.trim()
        val service = currentDraft.serviceDescription.trim()
        val calc = splitCalculation.value

        if (plate.isEmpty()) {
            _feedbackMessage.value = "Mohon isi plat nomor atau nama customer."
            return
        }
        if (service.isEmpty()) {
            _feedbackMessage.value = "Mohon isi jenis pekerjaan servis kaki-kaki."
            return
        }
        if (calc.grossAmount <= 0L) {
            _feedbackMessage.value = "Nominal dana masuk dari customer harus lebih dari Rp 0."
            return
        }

        val nowMillis = System.currentTimeMillis()
        val parts = currentDraft.parts
            .filter {
                it.name.isNotBlank() ||
                    it.sourceType == PartSourceType.BUY_NEW ||
                    it.parsedCustomerPrice() > 0L
            }
            .mapIndexed { index, item ->
                PartItem(
                    name = item.name.trim().ifEmpty { "Sparepart #${index + 1}" },
                    sourceType = item.sourceType.name,
                    buyPrice = item.parsedBuyPrice(),
                    customerPrice = item.parsedCustomerPrice()
                )
            }

        val tx = WorkshopTransaction(
            userId = currentUserId,
            receiptNumber = generateReceiptNumber(nowMillis),
            customerOrPlate = plate,
            serviceDescription = service,
            serviceFee = calc.serviceFee,
            grossAmount = calc.grossAmount,
            paymentMethod = currentDraft.paymentMethod.name,
            inputBy = currentDraft.inputBy.name,
            parts = parts,
            totalPartsCost = calc.totalPartsCost,
            totalCustomerPartsPrice = calc.totalCustomerPartsPrice,
            kioskFee = calc.kioskFee,
            workerShare = calc.workerShare,
            netProfit = calc.netProfit,
            mySharePercent = calc.mySharePercent.toLong(),
            myShareAmount = calc.myShareAmount,
            partnerShareAmount = calc.partnerShareAmount,
            settlementStatus = currentDraft.settlementStatus.name,
            proofImageBase64 = currentDraft.proofImageBase64,
            transactionDateMillis = nowMillis
        )

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addTransaction(currentUserId, tx)
            _isSaving.value = false
            result.onSuccess { savedTx ->
                resetDraftToDefault()
                _feedbackMessage.value = "Transaksi ${savedTx.receiptNumber} berhasil disimpan."
                if (andPrintReceipt) {
                    onReadyToPrint(savedTx)
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan transaksi."
            }
        }
    }

    fun toggleSettlementStatus(transaction: WorkshopTransaction) {
        val nextStatus = if (transaction.settlementStatusEnum() == SettlementStatus.SETTLED) {
            SettlementStatus.PENDING
        } else {
            SettlementStatus.SETTLED
        }
        viewModelScope.launch {
            repository.updateSettlementStatus(currentUserId, transaction.id, nextStatus)
                .onSuccess {
                    _feedbackMessage.value = "Status setoran ${transaction.customerOrPlate} diubah ke ${nextStatus.label}."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Gagal memperbarui status setoran."
                }
        }
    }

    fun markWeekSettlement(recap: WeeklyRecap, targetStatus: SettlementStatus) {
        val idsToUpdate = recap.transactions
            .filter { it.settlementStatusEnum() != targetStatus }
            .map { it.id }
        if (idsToUpdate.isEmpty()) {
            _feedbackMessage.value = "Semua transaksi pada minggu ini sudah berstatus ${targetStatus.label}."
            return
        }
        viewModelScope.launch {
            repository.batchUpdateSettlementStatus(currentUserId, idsToUpdate, targetStatus)
                .onSuccess {
                    _feedbackMessage.value = "${idsToUpdate.size} transaksi mingguan ditandai ${targetStatus.label}."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Gagal memperbarui setoran mingguan."
                }
        }
    }

    fun deleteTransaction(transaction: WorkshopTransaction) {
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, transaction.id)
                .onSuccess {
                    _feedbackMessage.value = "Transaksi ${transaction.customerOrPlate} telah dihapus."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Gagal menghapus transaksi."
                }
        }
    }

    fun saveWorkshopProfile(
        workshopName: String,
        workshopAddress: String,
        workshopPhone: String,
        defaultMySharePercent: Int
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveProfile(
                userId = currentUserId,
                workshopName = workshopName,
                workshopAddress = workshopAddress,
                workshopPhone = workshopPhone,
                defaultMySharePercent = defaultMySharePercent
            ).onSuccess {
                _feedbackMessage.value = "Pengaturan identitas bengkel berhasil disimpan."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan pengaturan bengkel."
            }
            _isSaving.value = false
        }
    }

    fun clearFeedbackMessage() {
        _feedbackMessage.value = null
    }

    private companion object {
        const val TAG = "KasKakiVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
