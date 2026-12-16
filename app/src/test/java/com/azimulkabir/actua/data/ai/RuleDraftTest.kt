package com.azimulkabir.actua.data.ai

import com.azimulkabir.actua.data.rules.RuleValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleDraftTest {
    private val request = RuleDraft.Request(
        "budget",
        listOf(RuleDraft.Payee("p1", "Corner Cafe"), RuleDraft.Payee("p2", "Cafe Nero")),
        listOf(RuleDraft.Category("c1", "Restaurants", "Food"), RuleDraft.Category("c2", "Groceries", "Food")),
    )

    @Test
    fun payloadContainsOnlyPayeeAndCategoryNames() {
        val json = RuleDraft.payload(request).toString()
        assertTrue(json.contains("Corner Cafe") && json.contains("Restaurants"))
        assertFalse(json.contains("p1") || json.contains("c1") || json.contains("budget"))
    }

    @Test
    fun parsesReferencesAndDropsInvalidOnes() {
        val draft = RuleDraft.parse("""{"payees":[1,2,2,9,"x"],"category":2,"cleared":true,"extra":1}""", request)!!
        assertEquals(request.payees, draft.payees)
        assertEquals("c2", draft.category?.id)
        assertEquals(true, draft.cleared)
    }

    @Test
    fun unknownCategoryAndMalformedAnswersAreRejectedOrIgnored() {
        assertNull(RuleDraft.parse("""{"category":7}""", request)!!.category)
        assertNull(RuleDraft.parse("not json", request))
        assertNull(RuleDraft.parse("""{} trailing""", request))
        assertTrue(RuleDraft.parse("{}", request)!!.isEmpty)
    }

    @Test
    fun buildsRuleWithManualCategoryWhenUnresolved() {
        val rule = RuleDraft.toRule(RuleDraft.Draft(request.payees, null, null))
        assertEquals("oneOf", rule.conditions.single().op)
        assertEquals(RuleValue.Null, rule.actions.single().value)
        val single = RuleDraft.toRule(RuleDraft.Draft(request.payees.take(1), request.categories[0], false))
        assertEquals("is", single.conditions.single().op)
        assertEquals(RuleValue.Text("c1"), single.actions[0].value)
        assertEquals(RuleValue.Flag(false), single.actions[1].value)
    }
}
