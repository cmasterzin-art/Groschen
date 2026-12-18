package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankCategorySuggestionsTest {
    private val budget = listOf(
        "c1" to "Alimentação", "c2" to "Supermercado", "c3" to "Transporte", "c4" to "Salário", "c5" to "Saúde",
    )

    @Test fun foodSuggestsAlimentacao() = assertEquals("c1", BankCategorySuggestions.suggest("Food and drinks", budget))

    @Test fun groceriesSuggestsSupermercado() = assertEquals("c2", BankCategorySuggestions.suggest("Groceries", budget))

    @Test fun taxiSuggestsTransporte() = assertEquals("c3", BankCategorySuggestions.suggest("Taxi and ride-hailing", budget))

    @Test fun salarySuggestsSalario() = assertEquals("c4", BankCategorySuggestions.suggest("Salary", budget))

    @Test fun pharmacyIgnoresAccents() = assertEquals("c5", BankCategorySuggestions.suggest("Pharmacy", budget))

    @Test fun noMatchIsNull() = assertNull(BankCategorySuggestions.suggest("Gambling", budget))

    @Test fun englishBudgetNamesWork() =
        assertEquals("e2", BankCategorySuggestions.suggest("Restaurants", listOf("e1" to "Rent", "e2" to "Food")))
}
