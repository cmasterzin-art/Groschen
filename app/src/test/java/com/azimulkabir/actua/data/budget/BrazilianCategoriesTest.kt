package com.azimulkabir.actua.data.budget

import com.azimulkabir.actua.data.budget.model.ActualCategory
import com.azimulkabir.actua.data.budget.model.ActualCategoryGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrazilianCategoriesTest {
    private val food = "541836f1-e756-4473-a5d0-6c1d3f06c7fa"
    private val general = "af375fd4-d759-46b3-bffe-74a856151d57"
    private fun groups(vararg names: Pair<String, String>) = listOf(
        ActualCategoryGroup("fc3825fd-b982-4b72-b768-5b30844cf832", "Usual Expenses", false, false, 1.0,
            names.map { (id, name) -> ActualCategory(id = id, name = name, groupId = "fc3825fd-b982-4b72-b768-5b30844cf832", isIncome = false, hidden = false, sortOrder = 1.0) }),
        ActualCategoryGroup("2E1F5BDB-209B-43F9-AF2C-3CE28E380C00", "Income", true, false, 2.0, emptyList()),
    )

    @Test fun onlyUntouchedDefaultsAreRenamed() {
        val plan = BrazilianCategories.plan(groups(food to "Food", general to "Bagunça", "minha" to "mercado"))
        assertTrue(BrazilianCategories.Change(food, false, "Food", "Alimentação", "fc3825fd-b982-4b72-b768-5b30844cf832") in plan)
        assertFalse(plan.any { it.id == general || it.id == "minha" })
        // The user's own "mercado" is the Mercado category.
        assertFalse(plan.any { it.to == "Mercado" })
        assertTrue(plan.any { it.id == null && it.to == "Moradia" })
        assertEquals(plan.map { it.to }.distinct().size, plan.map { it.to }.size)
    }

    @Test fun aBudgetTheUserShapedIsNotTouched() {
        val own = groups("a" to "Casa").map { it.copy(name = "Meu " + it.name) }
        assertEquals(emptyList<BrazilianCategories.Change>(), BrazilianCategories.plan(own))
    }
}
