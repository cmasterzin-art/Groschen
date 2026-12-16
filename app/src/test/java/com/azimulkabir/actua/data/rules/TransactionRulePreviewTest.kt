package com.azimulkabir.actua.data.rules

import com.azimulkabir.actua.data.budget.model.ActualTransaction
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.model.Type
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionRulePreviewTest {
    private val choices = RulePreviewChoices(
        accountNames = mapOf("checking" to "Checking", "cash" to "Cash", "tracking" to "Tracking"),
        offBudgetAccountIds = setOf("tracking"),
        categoryNames = mapOf("food" to "Food"),
        payeeNames = mapOf("shop" to "Shop"),
    )

    @Test fun `maps a multi-action rule into visible draft fields`() {
        val result = RulesEngine.apply(actual(), listOf(Rule(
            "shop-rule", Rule.Stage.DEFAULT, Rule.ConditionsOp.AND,
            listOf(Rule.Condition("is", "payee", RuleValue.Text("shop"))),
            listOf(
                Rule.Action("set", "account", RuleValue.Text("cash")),
                Rule.Action("set", "category", RuleValue.Text("food")),
                Rule.Action("set", "cleared", RuleValue.Flag(true)),
                Rule.Action("set", "notes", RuleValue.Text("Rule note")),
                Rule.Action("set", "payee_name", RuleValue.Text("Coffee Shop")),
                Rule.Action("set", "date", RuleValue.Text("2026-09-12")),
                Rule.Action("set", "amount", RuleValue.Number(1250.0)),
            ),
        )), RuleContext(payeeNames = mapOf("shop" to "Shop")))

        val preview = TransactionRulePreview.map(draft(), result, choices)

        assertEquals("Cash", preview.account)
        assertEquals("cash", preview.accountId)
        assertEquals("Food", preview.category)
        assertEquals("food", preview.categoryId)
        assertTrue(preview.cleared)
        assertEquals("Rule note", preview.notes)
        assertEquals("Coffee Shop", preview.payee)
        assertEquals("20260912", preview.date)
        assertEquals(1250L, preview.amountCents)
        assertEquals(Type.INCOME, preview.type)
        assertTrue(preview.rulesApplied)
    }

    @Test fun `rejects invalid targets and clears category for off-budget account`() {
        val invalid = RuleRunResult(
            actual().copy(accountId = "missing", categoryId = "missing"),
            setOf("account", "category"), null, false,
        )
        val invalidPreview = TransactionRulePreview.map(draft(), invalid, choices)
        assertEquals("Checking", invalidPreview.account)
        assertEquals("checking", invalidPreview.accountId)
        assertEquals("Existing", invalidPreview.category)
        assertEquals("existing", invalidPreview.categoryId)

        val offBudget = invalid.copy(
            transaction = actual().copy(accountId = "tracking", categoryId = "food"),
        )
        val offBudgetPreview = TransactionRulePreview.map(draft(), offBudget, choices)
        assertEquals("Tracking", offBudgetPreview.account)
        assertEquals("tracking", offBudgetPreview.accountId)
        assertEquals("", offBudgetPreview.category)
        assertNull(offBudgetPreview.categoryId)
    }

    @Test fun `transfer draft keeps payee, category and type fixed while notes and cleared apply`() {
        val transferDraft = Transaction(
            id = "", date = "20260913", payee = "Transfer: Savings", category = "",
            account = "Checking", amount = -100, cleared = false, amountCents = 10_000,
            type = Type.TRANSFER, transferAccount = "Savings",
        )
        val result = RuleRunResult(
            actual().copy(
                payeeId = "transfer-savings", transferAccountId = "savings",
                notes = "#transfer-test", cleared = true, categoryId = "food",
            ),
            setOf("notes", "cleared", "category"), null, false,
        )

        val preview = TransactionRulePreview.map(transferDraft, result, choices)

        assertEquals(Type.TRANSFER, preview.type)
        assertEquals("Transfer: Savings", preview.payee)
        assertEquals("", preview.category)
        assertEquals("#transfer-test", preview.notes)
        assertTrue(preview.cleared)
        assertEquals("Savings", preview.transferAccount)
    }

    @Test fun `text draft takes rule category while keeping the supplied amount`() {
        val form = draft().copy(category = "", categoryId = null, amount = -42, amountCents = -4250)
        val preview = TransactionRulePreview.mapDraft(
            form, draftRule(), choices, DraftRuleFields(false, true, false, true, false),
            historyCategory = { error("A rule category should take precedence") },
        )

        assertEquals("Food", preview.category)
        assertEquals("Cash", preview.account)
        assertEquals(-4250L, preview.amountCents)
        assertEquals("Rule note", preview.notes)
        assertFalse(preview.categoryIsExplicit)
    }

    @Test fun `text draft keeps explicit category account amount date and direction`() {
        val form = draft().copy(categoryIsExplicit = true, amountCents = -1000, notes = "Described note")
        val preview = TransactionRulePreview.mapDraft(
            form, draftRule(), choices, DraftRuleFields(true, true, true, true, true),
            historyCategory = { error("An explicit category should take precedence") },
        )

        assertEquals(form.category, preview.category)
        assertEquals(form.categoryId, preview.categoryId)
        assertTrue(preview.categoryIsExplicit)
        assertEquals(form.account, preview.account)
        assertEquals(form.accountId, preview.accountId)
        assertEquals(form.amountCents, preview.amountCents)
        assertEquals(form.date, preview.date)
        assertEquals(form.type, preview.type)
        assertEquals(form.notes, preview.notes)
        assertTrue(preview.cleared)
    }

    @Test fun `text draft keeps an explicit category when a rule would move it off budget`() {
        val form = draft().copy(categoryIsExplicit = true)
        val offBudget = RuleRunResult(
            actual().copy(accountId = "tracking"), setOf("account"), null, false,
        )
        val preview = TransactionRulePreview.mapDraft(
            form, offBudget, choices, DraftRuleFields(false, false, false, false, false),
            historyCategory = { null },
        )
        assertEquals(form.account, preview.account)
        assertEquals(form.category, preview.category)
        assertTrue(preview.categoryIsExplicit)
        assertTrue(preview.rulesApplied)
    }

    @Test fun `text draft treats payee history as an editable suggestion`() {
        val form = draft().copy(category = "", categoryId = null)
        val unchanged = RuleRunResult(actual(), emptySet(), null, false)
        val inferred = TransactionRulePreview.mapDraft(
            form, unchanged, choices, DraftRuleFields(false, true, false, false, false),
            historyCategory = { "food" },
        )
        assertEquals("Food", inferred.category)
        assertEquals("food", inferred.categoryId)
        assertFalse(inferred.categoryIsExplicit)

        val newPayee = TransactionRulePreview.mapDraft(
            form.copy(payee = "New shop"), unchanged, choices, DraftRuleFields(false, true, false, false, false),
            historyCategory = { null },
        )
        assertEquals("", newPayee.category)
        assertNull(newPayee.categoryId)
    }

    private fun draftRule() = RulesEngine.apply(actual(), listOf(Rule(
        "shop-rule", Rule.Stage.DEFAULT, Rule.ConditionsOp.AND,
        listOf(Rule.Condition("is", "payee", RuleValue.Text("shop"))),
        listOf(
            Rule.Action("set", "account", RuleValue.Text("cash")),
            Rule.Action("set", "category", RuleValue.Text("food")),
            Rule.Action("set", "amount", RuleValue.Number(1250.0)),
            Rule.Action("set", "date", RuleValue.Text("2026-09-12")),
            Rule.Action("set", "notes", RuleValue.Text("Rule note")),
            Rule.Action("set", "cleared", RuleValue.Flag(true)),
        ),
    )))

    private fun draft() = Transaction(
        id = "", date = "20260913", payee = "Shop", category = "Existing",
        account = "Checking", amount = -10, cleared = false, amountCents = 1000,
        type = Type.EXPENSE, accountId = "checking", categoryId = "existing",
    )

    private fun actual() = ActualTransaction(
        id = "preview", accountId = "checking", date = 20260913, amountCents = -1000,
        payeeId = "shop", payeeName = "Shop", categoryId = null, categoryName = null,
        notes = null, cleared = false, reconciled = false, transferId = null,
        isParent = false, parentId = null, tombstone = false, sortOrder = null,
        importedPayee = "Shop", scheduleId = null, transferAccountId = null,
    )
}
