package com.azimulkabir.actua.ui.navigation

import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.transactions.accountRunningBalances
import com.azimulkabir.actua.ui.transactions.matchesRegisterAccount
import org.junit.Assert.*
import org.junit.Test

class RegisterAccountRouteTest {
    private val a = Account("Conta", 0, "Checking", id = "profile-a")
    private val b = a.copy(id = "profile-b")
    private fun row(id: String, accountId: String?, name: String, cents: Long) =
        Transaction(id, "20261201", "Synthetic", "", name, 0, true, amountCents = cents, accountId = accountId)

    @Test fun explicitIdSurvivesRenameAndLegacyNamesMustBeUnambiguous() {
        assertEquals(b, resolveRegisterAccount(listOf(a, b), b.id, "old label"))
        assertNull(resolveRegisterAccount(listOf(a), b.id, a.name))
        assertNull(resolveRegisterAccount(listOf(a, b), null, a.name))
        assertEquals(a, resolveRegisterAccount(listOf(a), null, a.name))
        assertNull(resolveRegisterAccount(listOf(a, b), null, null))
    }

    @Test fun searchUpcomingAndRunningBalanceCannotLeakANamesakesRows() {
        val selected = row("second", b.id, "Conta", 75)
        val renamed = row("earlier", b.id, "old label", 25)
        val other = row("wrong", a.id, "Conta", 20_000)
        val noId = row("unknown", null, "Conta", -5)
        val scheduled = selected.copy(id = "future", isUpcoming = true)
        val foreignScheduled = other.copy(id = "foreign-future", isUpcoming = true)
        val candidates = listOf(scheduled, foreignScheduled, selected, noId, other, renamed)
        assertEquals(listOf("future", "second", "earlier"), candidates.filter {
            matchesRegisterAccount(it, b.name, b.id, allowNameOnlyRows = false)
        }.map { it.id })
        assertEquals(mapOf("earlier" to 25L, "second" to 100L), accountRunningBalances(
            candidates.filterNot { it.isUpcoming }, b.name, b.id, allowNameOnlyRows = false,
        ))
        assertFalse(matchesRegisterAccount(other, a.name, b.id, allowNameOnlyRows = true))
        assertFalse(matchesRegisterAccount(other, a.name, null, allowNameOnlyRows = false))
        assertTrue(matchesRegisterAccount(noId, a.name, a.id, allowNameOnlyRows = true))
        assertTrue(matchesRegisterAccount(other, null, null, allowNameOnlyRows = false))
    }
}
