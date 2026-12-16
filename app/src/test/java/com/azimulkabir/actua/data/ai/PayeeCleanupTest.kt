package com.azimulkabir.actua.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PayeeCleanupTest {
    private val a = PayeeCleanup.Payee("p1", "SQ *BEAN HOUSE 0421", transactions = 7, rules = 1)
    private val b = PayeeCleanup.Payee("p2", "BEAN HOUSE NYC", transactions = 3, rules = 2)
    private val c = PayeeCleanup.Payee("p3", "Corner Market", transactions = 4)
    private val clean = PayeeCleanup.Payee("p9", "Bean House", transactions = 12)
    private val request = PayeeCleanup.Request("budget", listOf(a, b, c), listOf(a, b, c, clean))

    @Test
    fun payloadContainsOnlySelectedPayeeNames() {
        val json = PayeeCleanup.payload(request).toString()
        assertTrue(json.contains("BEAN HOUSE NYC") && json.contains("Corner Market"))
        assertFalse(json.contains("p1") || json.contains("budget") || json.contains("Bean House\""))
    }

    @Test
    fun parsesGroupsAndDropsInvalidReferencesAndRepeats() {
        val raw = """{"groups":[{"payees":[1,2,2,9,"x"],"name":" Bean   House "},{"payees":[2,3],"name":"Market"},{"payees":[3],"name":"Corner Market"},{"payees":[],"name":"X"}]}"""
        val proposals = PayeeCleanup.parse(raw, request)!!
        assertEquals(2, proposals.size)
        assertEquals(listOf(a, b), proposals[0].members)
        assertEquals("Bean House", proposals[0].name)
        assertEquals(listOf(c), proposals[1].members)
        assertEquals("Market", proposals[1].name)
    }

    @Test
    fun rejectsMalformedAnswersAndUnusableNames() {
        assertNull(PayeeCleanup.parse("not json", request))
        assertNull(PayeeCleanup.parse("""{"groups":[]} trailing""", request))
        assertTrue(PayeeCleanup.parse("{}", request)!!.isEmpty())
        assertTrue(PayeeCleanup.parse("""{"groups":[{"payees":[1],"name":""},{"payees":[1],"name":"${"x".repeat(81)}"}]}""", request)!!.isEmpty())
    }

    @Test
    fun matchingExistingPayeeBecomesTheMergeTarget() {
        val plan = PayeeCleanup.plan(PayeeCleanup.Proposal(listOf(a, b), "bean house"), "bean house", request.existing)!!
        assertEquals(clean, plan.target)
        assertEquals(listOf(a, b), plan.merged)
        assertNull(plan.newName)
        assertEquals(10 + 12, plan.transactionsAffected)
        assertEquals(3, plan.rulesAffected)
    }

    @Test
    fun newNameKeepsBusiestMemberAndRenamesIt() {
        val plan = PayeeCleanup.plan(PayeeCleanup.Proposal(listOf(a, b), "Beanhouse Cafe"), "Beanhouse Cafe", request.existing)!!
        assertEquals(a, plan.target)
        assertEquals(listOf(b), plan.merged)
        assertEquals("Beanhouse Cafe", plan.newName)
    }

    @Test
    fun singlePayeeRenamesAndNoOpIsNull() {
        val rename = PayeeCleanup.plan(PayeeCleanup.Proposal(listOf(c), "Corner Market Ltd"), "Corner Market Ltd", request.existing)!!
        assertTrue(rename.merged.isEmpty())
        assertEquals("Corner Market Ltd", rename.newName)
        assertNull(PayeeCleanup.plan(PayeeCleanup.Proposal(listOf(c), "Corner Market"), "Corner Market", request.existing))
        assertNull(PayeeCleanup.plan(PayeeCleanup.Proposal(listOf(c), "x"), "   ", request.existing))
    }

    @Test
    fun requestRefusesEmptyOrOversizedSelections() {
        assertNull(PayeeCleanup.request("b", emptyList(), emptyList()))
        val many = (1..PayeeCleanup.MAX_PAYEES + 1).map { PayeeCleanup.Payee("p$it", "Name $it") }
        assertNull(PayeeCleanup.request("b", many, many))
    }
}
