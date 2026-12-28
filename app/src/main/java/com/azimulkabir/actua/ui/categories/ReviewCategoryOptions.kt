package com.azimulkabir.actua.ui.categories

import com.azimulkabir.actua.data.bank.AssistantCategory
import com.azimulkabir.actua.data.bank.BankCategorySuggestions.normalize

/** Search by name, not id. Keep both directions selectable, with the likely one listed first. */
internal fun reviewCategoryOptions(options: List<AssistantCategory>, incoming: Boolean, query: String): List<AssistantCategory> {
    val needle = normalize(query.trim())
    return options.filter { needle.isEmpty() || needle in normalize(it.name) }.sortedBy { it.isIncome != incoming }
}
