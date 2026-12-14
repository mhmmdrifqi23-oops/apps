package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.DraftPartItem
import com.example.data.model.InputBy
import com.example.data.model.PartSourceType
import com.example.data.model.PaymentMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.TransactionDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.draftDataStore: DataStore<Preferences> by preferencesDataStore(name = "kaskaki_draft_prefs")

class DraftPreferencesRepository(private val context: Context) {

    private fun keyForUser(userId: String) = stringPreferencesKey("draft_json_$userId")

    suspend fun loadDraft(userId: String): TransactionDraft? = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext null
        val prefs = context.draftDataStore.data.first()
        val raw = prefs[keyForUser(userId)] ?: return@withContext null
        runCatching { decodeDraft(raw) }.getOrNull()
    }

    suspend fun saveDraft(userId: String, draft: TransactionDraft) = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext
        val encoded = encodeDraft(draft)
        context.draftDataStore.edit { prefs ->
            prefs[keyForUser(userId)] = encoded
        }
    }

    suspend fun clearDraft(userId: String) = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext
        context.draftDataStore.edit { prefs ->
            prefs.remove(keyForUser(userId))
        }
    }

    private fun encodeDraft(draft: TransactionDraft): String {
        val partsArray = JSONArray()
        draft.parts.forEach { part ->
            partsArray.put(
                JSONObject().apply {
                    put("localId", part.localId)
                    put("name", part.name)
                    put("sourceType", part.sourceType.name)
                    put("buyPriceText", part.buyPriceText)
                    put("customerPriceText", part.customerPriceText)
                }
            )
        }
        return JSONObject().apply {
            put("customerOrPlate", draft.customerOrPlate)
            put("serviceDescription", draft.serviceDescription)
            put("serviceFeeText", draft.serviceFeeText)
            put("grossAmountText", draft.grossAmountText)
            put("autoSyncGross", draft.autoSyncGross)
            put("paymentMethod", draft.paymentMethod.name)
            put("inputBy", draft.inputBy.name)
            put("parts", partsArray)
            put("kioskFeeText", draft.kioskFeeText)
            put("workerShareText", draft.workerShareText)
            put("mySharePercent", draft.mySharePercent)
            put("settlementStatus", draft.settlementStatus.name)
            put("proofImageBase64", draft.proofImageBase64)
        }.toString()
    }

    private fun decodeDraft(raw: String): TransactionDraft {
        val json = JSONObject(raw)
        val partsArray = json.optJSONArray("parts")
        val partsList = buildList {
            if (partsArray != null) {
                for (i in 0 until partsArray.length()) {
                    val obj = partsArray.optJSONObject(i) ?: continue
                    add(
                        DraftPartItem(
                            localId = obj.optString("localId", "part_${i + 1}"),
                            name = obj.optString("name", ""),
                            sourceType = PartSourceType.fromRaw(obj.optString("sourceType")),
                            buyPriceText = obj.optString("buyPriceText", ""),
                            customerPriceText = obj.optString("customerPriceText", "")
                        )
                    )
                }
            }
        }
        return TransactionDraft(
            customerOrPlate = json.optString("customerOrPlate", ""),
            serviceDescription = json.optString("serviceDescription", ""),
            serviceFeeText = json.optString("serviceFeeText", ""),
            grossAmountText = json.optString("grossAmountText", ""),
            autoSyncGross = json.optBoolean("autoSyncGross", true),
            paymentMethod = PaymentMethod.fromRaw(json.optString("paymentMethod")),
            inputBy = InputBy.fromRaw(json.optString("inputBy")),
            parts = if (partsList.isEmpty()) listOf(DraftPartItem(localId = "part_1")) else partsList,
            kioskFeeText = json.optString("kioskFeeText", "0"),
            workerShareText = json.optString("workerShareText", "0"),
            mySharePercent = json.optInt("mySharePercent", 50).coerceIn(0, 100),
            settlementStatus = SettlementStatus.fromRaw(json.optString("settlementStatus")),
            proofImageBase64 = json.optString("proofImageBase64", "")
        )
    }
}
