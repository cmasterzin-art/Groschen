package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.institution.BankAccountSnapshot
import com.azimulkabir.actua.data.bank.institution.LoanContract
import com.azimulkabir.actua.data.bank.institution.SnapshotKind
import com.azimulkabir.actua.data.network.BankSyncDownload
import com.azimulkabir.actua.data.network.ProviderAccount
import com.azimulkabir.actua.data.network.ProviderAccountsResult
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

/** Synthetic, deliberately colliding provider IDs. No credentials are supplied to a server. */
class DevicePluggyProfilesSourceTest {
    private val a = PluggyProfileSlot.PRIMARY
    private val b = PluggyProfileSlot.SECONDARY
    private val projectA = PluggyCredentials("app-a", "demo-a", listOf("item-a"))
    private val projectB = PluggyCredentials("app-b", "demo-b", listOf("item-b"))
    private val profiles = linkedMapOf(b to projectB, a to projectA)
    private val date = "2026-01-01"

    private class Fake(val list: () -> ProviderAccountsResult) : PluggyAiSource {
        val calls = mutableListOf<Pair<String, String>>()
        override fun accounts() = list()
        override fun download(accountId: String, startDate: String): BankSyncDownload {
            calls += accountId to startDate
            return BankSyncDownload(accountId, emptyList(), "ok")
        }
    }

    private fun accounts(vararg ids: String) = ProviderAccountsResult.Available(ids.map {
        ProviderAccount(it, "Conta", "Itaú", it, 40.0)
    })

    @Test fun sameRawAccountAndInvestmentAreIndependentButEachKnownIdIsListedOnce() {
        val first = Fake { accounts("acc-1", "acc-1", "investment:fund") }
        val second = Fake { accounts("acc-1", "investment:fund") }
        val source = DevicePluggyProfilesSource(profiles) { slot, _ -> if (slot == a) first else second }
        val bAcc = PluggyProfileIds.external(b, projectB.clientId, "acc-1")
        val bInvestment = PluggyProfileIds.external(b, projectB.clientId, "investment:fund")
        val result = source.accounts() as ProviderAccountsResult.Available
        assertEquals(listOf("acc-1", "investment:fund", bAcc, bInvestment), result.accounts.map { it.id })
        assertEquals(result.accounts.map { it.id }, result.accounts.map { it.bankId })
        assertTrue(bInvestment.startsWith("investment:"))
        assertFalse(bAcc.contains(projectB.clientId))
        assertEquals(PluggyProfileIds.scope(bAcc), PluggyProfileIds.scope(bInvestment))
        assertNotEquals(PluggyProfileIds.scope("acc-1"), PluggyProfileIds.scope(bAcc))
        assertEquals(bInvestment, source.download(bInvestment, date).externalAccountId)
        assertEquals(bAcc, source.download(bAcc, date).externalAccountId)
        assertTrue(first.calls.isEmpty())
        assertEquals(listOf("investment:fund" to date, "acc-1" to date), second.calls)
        assertEquals("acc-1", source.download("acc-1", date).externalAccountId)
        assertEquals(listOf("acc-1" to date), first.calls)
    }

    @Test fun boundRawLinkSurvivesBothSlotMovesButNeverCallsReplacementWithSameRawId() {
        val tag = PluggyProfileIds.applicationTag(projectA.clientId)
        val first = Fake { accounts("acc-1") }
        val second = Fake { accounts("acc-1") }
        val swapped = DevicePluggyProfilesSource(mapOf(a to projectB, b to projectA)) { slot, _ ->
            if (slot == a) first else second
        }
        assertEquals("acc-1", swapped.downloadForOrigin("acc-1", date, tag).externalAccountId)
        assertTrue(first.calls.isEmpty())
        assertEquals(listOf("acc-1" to date), second.calls)
        val inB = PluggyProfileIds.external(b, projectA.clientId, "investment:fund")
        val movedBack = DevicePluggyProfilesSource(mapOf(a to projectA)) { _, _ -> second }
        assertEquals(inB, movedBack.downloadForOrigin(inB, date, tag).externalAccountId)
        assertEquals("investment:fund" to date, second.calls.last())
        val replaced = DevicePluggyProfilesSource(mapOf(a to projectB)) { _, _ -> error("unrelated app contacted") }
        assertEquals("attention-required", replaced.downloadForOrigin("acc-1", date, tag).status)
        val same = swapped.accounts() as ProviderAccountsResult.Available
        assertEquals(listOf(PluggyProfileIds.applicationTag(projectB.clientId), tag), same.accounts.map { it.pluggyOrigin })
    }

    @Test fun legacyAndExplicitRoutesAreNotInferredFromTodaysPrimarySlot() {
        val raw = "shared-account"
        val x = PluggyProfileIds.applicationTag(projectA.clientId)
        val y = PluggyProfileIds.applicationTag(projectB.clientId)
        assertEquals(x, PluggyOrigins.resolve(raw, null, x, false))
        assertEquals(PluggyOrigins.UNKNOWN, PluggyOrigins.resolve(raw, null, x, true))
        assertEquals(PluggyOrigins.SERVER, PluggyOrigins.resolve(raw, null, PluggyOrigins.NO_OLD_PRIMARY, true))
        assertEquals(x, PluggyOrigins.resolve(raw, PluggyOrigins.encoded(x, raw), y, true))
        assertEquals(PluggyOrigins.SERVER, PluggyOrigins.resolve(raw, PluggyOrigins.encoded(PluggyOrigins.SERVER, raw), x, true))
        assertEquals(PluggyOrigins.UNKNOWN, PluggyOrigins.resolve(raw, PluggyOrigins.encoded(x, "stale-other"), y, true))
        val moved = PluggyProfileIds.external(b, projectA.clientId, raw)
        assertEquals(x, PluggyOrigins.resolve(moved, null, y, true))
        assertTrue(PluggyOrigins.conflicts(raw, x, moved, x))
        assertTrue(PluggyOrigins.conflicts(moved, x, raw, x))
        assertFalse(PluggyOrigins.conflicts(raw, y, moved, x))
        assertFalse(PluggyOrigins.conflicts("investment:$raw", x, moved, x))
        assertTrue(PluggyOrigins.conflicts(raw, PluggyOrigins.UNKNOWN, moved, x))
    }

    @Test fun sameLoanKeyRepeatsWithinItsApplicationNotAcrossApplications() {
        val snapshot = BankAccountSnapshot(SnapshotKind.BANK, 0L, loans = listOf(LoanContract("loan1", "Demo", null)))
        val source = DevicePluggyProfilesSource(profiles, legacyLoanOrigin = PluggyProfileIds.applicationTag(projectA.clientId)) { _, _ ->
            object : PluggyAiSource {
                override fun accounts() = ProviderAccountsResult.Available(emptyList())
                override fun download(accountId: String, startDate: String) =
                    BankSyncDownload(accountId, emptyList(), "ok", snapshot = snapshot)
            }
        }
        fun loan(id: String) = source.download(id, date).snapshot!!.loans.single().id
        assertEquals("loan1", loan("acc-1"))
        val b1 = PluggyProfileIds.external(b, projectB.clientId, "acc-1")
        val b2 = PluggyProfileIds.external(b, projectB.clientId, "acc-2")
        assertNotEquals(loan("acc-1"), loan(b1))
        assertEquals(loan(b1), loan(b2))
    }

    @Test fun removedReplacedOrMalformedSecondProfileNeverUsesPrimaryOrInvokesNetwork() {
        val oldId = PluggyProfileIds.external(b, projectB.clientId, "acc-1")
        val replaced = DevicePluggyProfilesSource(profiles + (b to projectB.copy(clientId = "new"))) { _, _ ->
            throw AssertionError("unrelated application was queried")
        }
        val primaryOnly = DevicePluggyProfilesSource(mapOf(a to projectA)) { _, _ -> throw AssertionError("primary was queried") }
        val bad = listOf(oldId, "groschen-p2:bad", "investment:groschen-p2:x:a", "investment:investment:groschen-p2:bad")
        for (id in bad) {
            assertEquals(b, PluggyProfileIds.slot(id))
            assertEquals("attention-required", replaced.download(id, date).status)
            assertEquals("attention-required", primaryOnly.download(id, date).status)
        }
        assertNull(PluggyProfileIds.scope("investment:groschen-p2:x:a"))
        assertNotEquals(PluggyProfileIds.scope(oldId), PluggyProfileIds.scope(PluggyProfileIds.external(b, "new", "acc-1")))
        assertEquals(oldId, PluggyProfileIds.external(b, projectB.copy(clientSecret = "rotated").clientId, "acc-1"))
    }

    @Test fun rejectingOneApplicationDoesNotHideHealthyProfileOrBorrowItsKey() {
        val good = Fake { accounts("acc-1") }
        val source = DevicePluggyProfilesSource(profiles) { slot, _ ->
            if (slot == a) Fake { throw PluggyCredentialsRejected() } else good
        }
        val result = source.accounts() as ProviderAccountsResult.Available
        assertEquals(listOf(PluggyProfileIds.external(b, projectB.clientId, "acc-1")), result.accounts.map { it.id })
        assertTrue(result.problems.single().contains("Perfil 1"))
        assertTrue(good.calls.isEmpty())
    }

    @Test fun bothFailuresAreReportedNotAnEmptySuccess() {
        val source = DevicePluggyProfilesSource(profiles) { _, _ -> Fake { throw IllegalStateException("must-not-expose") } }
        val failure = source.accounts() as ProviderAccountsResult.Error
        assertTrue(failure.reason.contains("Perfil 1"))
        assertTrue(failure.reason.contains("Perfil 2"))
        assertFalse(failure.reason.contains("must-not-expose"))
    }

    @Test fun unreadableSecondProfileProducesWarningWithoutHidingPrimary() {
        val source = DevicePluggyProfilesSource(mapOf(a to projectA), unreadableSlots = setOf(b)) { _, _ -> Fake { accounts("acc-1") } }
        val result = source.accounts() as ProviderAccountsResult.Available
        assertEquals(listOf("acc-1"), result.accounts.map { it.id })
        assertTrue(result.problems.single().contains("Perfil 2"))
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsNotTurnedIntoPartialSuccess() {
        DevicePluggyProfilesSource(profiles) { _, _ -> Fake { throw CancellationException() } }.accounts()
    }
}
