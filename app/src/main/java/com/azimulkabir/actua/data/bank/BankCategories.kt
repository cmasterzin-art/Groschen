package com.azimulkabir.actua.data.bank

import com.azimulkabir.actua.data.bank.institution.OperationKind
import org.json.JSONObject

/** A Pluggy transaction category: its stable numeric id and the name Pluggy sends (in English). */
data class BankCategory(val id: String, val label: String)

/** Groschen only: reads the Pluggy category that `raw_synced_data` already keeps for each imported row. */
object BankCategories {
    private const val NAME_PREFIX = "name:"

    /** The key of a category known only by its name. Pluggy's own ids are numeric, so the two never collide. */
    fun nameKey(label: String): String = NAME_PREFIX + BankCategorySuggestions.normalize(label).trim().replace(Regex("\\s+"), " ")

    /** The flattened row's `categoryId`/`category`; the name stands in for a missing id. Null without either or JSON. */
    fun fromRaw(rawSyncedData: String?): BankCategory? {
        val json = rawSyncedData?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        val id = json.optString("categoryId").takeIf { json.has("categoryId") && !json.isNull("categoryId") && it.isNotBlank() }
        val label = json.optString("category").takeIf { json.has("category") && !json.isNull("category") && it.isNotBlank() }
        return BankCategory(id ?: label?.let(::nameKey) ?: return null, label ?: id!!)
    }
}

/**
 * Groschen only: the user's Pluggy category → budget category choices, kept in the synced
 * preference [PREFERENCE_ID] as `{pluggyCategoryId: budgetCategoryId}`. Actual ignores the key.
 */
object BankCategoryMap {
    const val PREFERENCE_ID = "groschen-bank-category-map"

    fun parse(json: String?): Map<String, String> {
        val obj = json?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return emptyMap()
        return obj.keys().asSequence().mapNotNull { key ->
            obj.optString(key).takeIf { !obj.isNull(key) && it.isNotBlank() }?.let { key to it }
        }.toMap()
    }

    fun serialize(map: Map<String, String>): String = JSONObject(map.toSortedMap() as Map<*, *>).toString()

    /**
     * Whether a row may take a mapped category: a Pluggy row in an on-budget account that is not a
     * transfer or split and has no category yet (the user, a rule or learning always win).
     */
    fun shouldApply(
        source: String?, offBudget: Boolean, categoryId: String?, transferId: String?, isParent: Boolean, parentId: String?,
        transferPayee: Boolean = false,
    ): Boolean = source == "pluggyai" && !offBudget && categoryId == null && transferId == null && !isParent &&
        parentId == null && !transferPayee

    /**
     * Checking rows ([pairs] are investment id → checking id) that got their category from the map on
     * this sync and then became a cofrinho transfer: the mapped category is taken back, since a transfer
     * is never mapped. Categories set by the user or a rule are not in [mappedIds].
     */
    fun mappedToClear(pairs: List<Pair<String, String>>, mappedIds: Set<String>): Set<String> =
        pairs.mapNotNullTo(HashSet()) { (_, checking) -> checking.takeIf { it in mappedIds } }

    /**
     * The budget category mapped to the row's Pluggy category or, failing that, to its kind of operation
     * ([operation], see [operationKey]), if it still exists in [liveCategoryIds].
     */
    fun categoryFor(rawSyncedData: String?, map: Map<String, String>, liveCategoryIds: Set<String>, operation: OperationKind? = null): String? =
        BankCategories.fromRaw(rawSyncedData)?.let { map[it.id] ?: map[BankCategories.nameKey(it.label)] }?.takeIf { it in liveCategoryIds }
            ?: operation?.let { map[operationKey(it)] }?.takeIf { it in liveCategoryIds }

    /** Map key of a kind of operation; Pluggy category ids are numeric, so the two never collide. */
    fun operationKey(kind: OperationKind): String = OPERATION_PREFIX + kind.name

    fun operationOf(key: String): OperationKind? =
        if (key.startsWith(OPERATION_PREFIX)) OperationKind.entries.firstOrNull { it.name == key.removePrefix(OPERATION_PREFIX) } else null

    /** Kinds a category makes sense for: transfers, card payments and cofrinho moves are not spending. */
    val CATEGORIZABLE = setOf(
        OperationKind.PIX_IN, OperationKind.PIX_OUT, OperationKind.PIX_QR, OperationKind.DEBIT_PURCHASE, OperationKind.CREDIT_PURCHASE,
        OperationKind.BOLETO, OperationKind.SUBSCRIPTION, OperationKind.YIELD, OperationKind.REFUND, OperationKind.CASHBACK,
        OperationKind.FEE, OperationKind.LOAN, OperationKind.SALARY, OperationKind.CASH,
    )

    private const val OPERATION_PREFIX = "op:"
}
