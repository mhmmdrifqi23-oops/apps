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
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.draftDataStore: DataStore<Preferences> by preferencesDataStore(name = "kaskaki_draft_prefs")

class DraftPreferencesRepository(private val context: Context) {

    private fun keyForUser(userId: String) = stringPreferencesKey("draft_json_$userId")

    suspend fun loadDraft(userId: String): TransactionDraft? {
        if (userId.isBlank()) return null
        val prefs = context.draftDataStore.data.first()
        val raw = prefs[keyForUser(userId)] ?: return null
        return runCatching { decodeDraft(raw) }.getOrNull()
    }

    suspend fun saveDraft(userId: String, draft: TransactionDraft) {
        if (userId.isBlank()) return
        val encoded = encodeDraft(draft)
        context.draftDataStore.edit { prefs ->
            prefs[keyForUser(userId)] = encoded
        }
    }

    suspend fun clearDraft(userId: String) {
        if (userId.isBlank()) return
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
                }
            )
        }
        return JSONObject().apply {
            put("customerOrPlate", draft.customerOrPlate)
            put("serviceDescription", draft.serviceDescription)
            put("grossAmountText", draft.grossAmountText)
            put("paymentMethod", draft.paymentMethod.name)
            put("inputBy", draft.inputBy.name)
            put("parts", partsArray)
            put("kioskFeeText", draft.kioskFeeText)
            put("workerShareText", draft.workerShareText)
            put("mySharePercent", draft.mySharePercent)
            put("settlementStatus", draft.settlementStatus.name)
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
                            buyPriceText = obj.optString("buyPriceText", "")
                        )
                    )
                }
            }
        }
        return TransactionDraft(
            customerOrPlate = json.optString("customerOrPlate", ""),
            serviceDescription = json.optString("serviceDescription", ""),
            grossAmountText = json.optString("grossAmountText", ""),
            paymentMethod = PaymentMethod.fromRaw(json.optString("paymentMethod")),
            inputBy = InputBy.fromRaw(json.optString("inputBy")),
            parts = if (partsList.isEmpty()) listOf(DraftPartItem(localId = "part_1")) else partsList,
            kioskFeeText = json.optString("kioskFeeText", "0"),
            workerShareText = json.optString("workerShareText", "0"),
            mySharePercent = json.optInt("mySharePercent", 50).coerceIn(0, 100),
            settlementStatus = SettlementStatus.fromRaw(json.optString("settlementStatus"))
        )
    }
}
