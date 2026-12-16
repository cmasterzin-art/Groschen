package com.azimulkabir.actua.data.ai

import com.azimulkabir.actua.data.receipts.ReceiptAiClient
import com.azimulkabir.actua.data.receipts.ReceiptAiConfig
import com.azimulkabir.actua.model.ReportWidget
import com.azimulkabir.actua.model.SpendingCategoryChange
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

internal object SpendingExplanation {
    /** References are request-local positions. Budget names, IDs, and transaction details stay on-device. */
    internal fun aggregates(widget: ReportWidget, currency: String): JSONObject {
        val rows = JSONArray()
        widget.spendingChanges.forEachIndexed { index, row ->
            rows.put(JSONObject()
                .put("reference", index + 1)
                .put("period_minor", row.current.spentCents)
                .put("comparison_minor", row.comparison.spentCents)
                .put("change_minor", row.changeCents))
        }
        return JSONObject()
            .put("currency", currency)
            .put("period_total_minor", widget.valueCents)
            .put("comparison_total_minor", widget.comparisonCents)
            .put("category_changes", rows)
    }

    suspend fun explain(config: ReceiptAiConfig, widget: ReportWidget, currency: String): List<SpendingCategoryChange>? {
        val prompt = """
            Compare net spending in two periods using the Actua-calculated aggregates in hundredths of the currency.
            Select up to three category references that best explain the change in total. Include a material offset
            if it helps explain the result. If the total is unchanged, select the largest opposing changes.
            Some smaller categories may be omitted. Never invent a cause, number, or category.
            Return only a JSON array of the selected integer references in order of relevance.
        """.trimIndent() + "\n\n" + aggregates(widget, currency)
        return ReceiptAiClient.generate(config, prompt, jpeg = null)?.let {
            parseSelection(it, widget.spendingChanges)
        }
    }

    internal fun parseSelection(raw: String, rows: List<SpendingCategoryChange>): List<SpendingCategoryChange>? =
        runCatching {
            val text = raw.trim()
            val body = if (text.startsWith("```json\n") && text.endsWith("```")) {
                text.removePrefix("```json\n").removeSuffix("```").trim()
            } else text
            val tokener = JSONTokener(body)
            val result = tokener.nextValue() as JSONArray
            require(tokener.nextClean() == '\u0000' && result.length() in 1..3)
            val references = (0 until result.length()).map { result.get(it) as Int }
            require(references.distinct().size == references.size && references.all { it in 1..rows.size })
            references.map { rows[it - 1] }
        }.getOrNull()
}
