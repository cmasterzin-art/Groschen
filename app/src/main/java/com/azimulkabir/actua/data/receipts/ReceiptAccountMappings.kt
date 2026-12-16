package com.azimulkabir.actua.data.receipts

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/**
 * The user's payment screenshot mappings ([ReceiptAccountMapping]), in their order, scoped to the local budget
 * ID. Device-local: they never enter the budget, its backups or sync, and are excluded from Android backup.
 */
class ReceiptAccountMappings(context: Context) {
    private val values = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun list(budgetId: String): List<ReceiptAccountMapping> {
        val json = JSONArray(values.getString(budgetId, null) ?: "[]")
        return (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val text = item.optString(TEXT).trim()
            val account = item.optString(ACCOUNT)
            if (text.isEmpty() || account.isEmpty()) null else ReceiptAccountMapping(text, account)
        }
    }

    fun save(budgetId: String, mappings: List<ReceiptAccountMapping>) {
        val json = JSONArray()
        mappings.filter { it.text.isNotBlank() && it.accountId.isNotBlank() }.forEach {
            json.put(JSONObject().put(TEXT, it.text.trim()).put(ACCOUNT, it.accountId))
        }
        values.edit { if (json.length() == 0) remove(budgetId) else putString(budgetId, json.toString()) }
    }

    companion object {
        const val PREFERENCES_NAME = "receipt_account_mappings"
        private const val TEXT = "text"
        private const val ACCOUNT = "account"
    }
}
