package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.SettlementStatus
import com.example.data.model.WorkshopProfile
import com.example.data.model.WorkshopTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WorkshopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus login Google terlebih dahulu.")
    }

    fun observeProfile(userId: String): Flow<WorkshopProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(WorkshopProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<WorkshopTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch." }
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkshopTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.transactionDateMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProfile(
        userId: String,
        workshopName: String,
        workshopAddress: String,
        workshopPhone: String,
        defaultMySharePercent: Int
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi akun berubah; operasi dibatalkan." }
            val trimmedName = workshopName.trim().take(80)
            require(trimmedName.isNotEmpty()) { "Nama bengkel wajib diisi." }
            val trimmedAddr = workshopAddress.trim().take(160)
            val trimmedPhone = workshopPhone.trim().take(40)
            val clampedPct = defaultMySharePercent.coerceIn(0, 100).toLong()

            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "workshopName" to trimmedName,
                        "workshopAddress" to trimmedAddr,
                        "workshopPhone" to trimmedPhone,
                        "defaultMySharePercent" to clampedPct,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "workshopName" to trimmedName,
                    "workshopAddress" to trimmedAddr,
                    "workshopPhone" to trimmedPhone,
                    "defaultMySharePercent" to clampedPct,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(userId: String, transaction: WorkshopTransaction): Result<WorkshopTransaction> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi akun berubah; operasi dibatalkan." }

            val customerOrPlate = transaction.customerOrPlate.trim().take(80)
            val serviceDescription = transaction.serviceDescription.trim().take(240)
            val receiptNumber = transaction.receiptNumber.trim().take(40)
            require(customerOrPlate.isNotEmpty()) { "Plat nomor / nama customer wajib diisi." }
            require(serviceDescription.isNotEmpty()) { "Jenis pekerjaan servis wajib diisi." }
            require(receiptNumber.isNotEmpty()) { "Nomor resi tidak valid." }
            require(transaction.grossAmount in 0L..1_000_000_000L) { "Nominal dana masuk di luar batas." }
            require(transaction.serviceFee in 0L..1_000_000_000L) { "Biaya jasa di luar batas." }
            require(transaction.parts.size <= 25) { "Maksimal 25 item sparepart per transaksi." }
            require(transaction.proofImageBase64.length <= 350_000) { "Ukuran foto bukti terlalu besar." }

            val docRef = db.collection("users").document(uid).collection("transactions").document()
            docPath = docRef.path

            val partsPayload = transaction.parts.take(25).map { part ->
                mapOf(
                    "name" to part.name.trim().take(80),
                    "sourceType" to part.sourceType,
                    "buyPrice" to part.buyPrice.coerceIn(0L, 1_000_000_000L),
                    "customerPrice" to part.customerPrice.coerceIn(0L, 1_000_000_000L)
                )
            }

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "receiptNumber" to receiptNumber,
                "customerOrPlate" to customerOrPlate,
                "serviceDescription" to serviceDescription,
                "serviceFee" to transaction.serviceFee.coerceIn(0L, 1_000_000_000L),
                "grossAmount" to transaction.grossAmount.coerceIn(0L, 1_000_000_000L),
                "paymentMethod" to transaction.paymentMethodEnum().name,
                "inputBy" to transaction.inputByEnum().name,
                "parts" to partsPayload,
                "totalPartsCost" to transaction.totalPartsCost.coerceIn(0L, 1_000_000_000L),
                "totalCustomerPartsPrice" to transaction.totalCustomerPartsPrice.coerceIn(0L, 1_000_000_000L),
                "kioskFee" to transaction.kioskFee.coerceIn(0L, 1_000_000_000L),
                "workerShare" to transaction.workerShare.coerceIn(0L, 1_000_000_000L),
                "netProfit" to transaction.netProfit.coerceIn(-1_000_000_000L, 1_000_000_000L),
                "mySharePercent" to transaction.mySharePercent.coerceIn(0L, 100L),
                "myShareAmount" to transaction.myShareAmount.coerceIn(-1_000_000_000L, 1_000_000_000L),
                "partnerShareAmount" to transaction.partnerShareAmount.coerceIn(-1_000_000_000L, 1_000_000_000L),
                "settlementStatus" to transaction.settlementStatusEnum().name,
                "transactionDateMillis" to transaction.transactionDateMillis.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (transaction.proofImageBase64.isNotBlank()) {
                payload["proofImageBase64"] = transaction.proofImageBase64
            }

            docRef.set(payload).await()
            Result.success(transaction.copy(id = docRef.id, userId = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSettlementStatus(
        userId: String,
        transactionId: String,
        status: SettlementStatus
    ): Result<Unit> {
        var docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi akun berubah." }
            require(transactionId.isNotBlank()) { "ID transaksi kosong." }
            val docRef = db.collection("users").document(uid).collection("transactions").document(transactionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "settlementStatus" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun batchUpdateSettlementStatus(
        userId: String,
        transactionIds: List<String>,
        status: SettlementStatus
    ): Result<Unit> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi akun berubah." }
            val validIds = transactionIds.filter { it.isNotBlank() }
            if (validIds.isEmpty()) return Result.success(Unit)
            validIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { txId ->
                    val ref = db.collection("users").document(uid).collection("transactions").document(txId)
                    batch.update(
                        ref,
                        mapOf(
                            "settlementStatus" to status.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        var docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi akun berubah." }
            require(transactionId.isNotBlank()) { "ID transaksi kosong." }
            val docRef = db.collection("users").document(uid).collection("transactions").document(transactionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
