package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.model.SplitLine
import com.azimulkabir.actua.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransferPartnerTest {
    private fun tx(id: String, date: String, account: String, transferTo: String? = null, splits: List<SplitLine> = emptyList()) =
        Transaction(
            id = id, date = date, payee = "", category = "", account = account, amount = 0, cleared = true,
            transferTransactionId = transferTo, splits = splits,
        )

    @Test fun `a transfer's partner is the row it is paired with`() {
        val out = tx("out", "2026-09-02", "Checking", transferTo = "in")
        val inn = tx("in", "2026-09-02", "Savings", transferTo = "out")
        assertEquals(inn, transferPartner(out, listOf(out, inn)))
        assertEquals(out, transferPartner(inn, listOf(out, inn)))
    }

    @Test fun `a transfer paired with a split line opens the split's parent row`() {
        val parent = tx("parent", "2026-09-02", "Checking", splits = listOf(SplitLine(childId = "child")))
        val partner = tx("partner", "2026-09-02", "Savings", transferTo = "child")
        assertEquals(parent, transferPartner(partner, listOf(parent, partner)))
    }

    @Test fun `no partner when it is not a transfer or the other side is not loaded`() {
        val plain = tx("plain", "2026-09-02", "Checking")
        assertNull(transferPartner(plain, listOf(plain)))
        val orphan = tx("orphan", "2026-09-02", "Checking", transferTo = "gone")
        assertNull(transferPartner(orphan, listOf(orphan)))
    }
}

class RegisterItemIndexTest {
    private fun tx(id: String, date: String) = Transaction(id, date, "", "", "Checking", 0, true)

    private val rows = listOf(tx("a", "2026-09-03"), tx("b", "2026-09-03"), tx("c", "2026-09-01"))
    private val byDate = rows.groupBy { it.date }

    @Test fun `grouped rows sit under one header per date after the account details and total`() {
        // details(0), total(1), header(2), a(3), b(4), header(5), c(6)
        assertEquals(3, registerItemIndex(true, true, rows, byDate, "a"))
        assertEquals(4, registerItemIndex(true, true, rows, byDate, "b"))
        assertEquals(6, registerItemIndex(true, true, rows, byDate, "c"))
    }

    @Test fun `without grouping or account details the rows follow the total`() {
        // total(0), a(1), b(2), c(3)
        assertEquals(3, registerItemIndex(false, false, rows, byDate, "c"))
        assertEquals(2, registerItemIndex(true, false, rows, byDate, "a"))
    }

    @Test fun `a row that is not listed has no position`() {
        assertNull(registerItemIndex(true, true, rows, byDate, "missing"))
    }
    @Test fun bankDifferenceNoticeOffsetsThePartnerInBothLayouts() {
        assertEquals(4, registerItemIndex(true, true, rows, byDate, "a", hasBankBalanceNotice = true))
        assertEquals(3, registerItemIndex(true, false, rows, byDate, "a", hasBankBalanceNotice = true))
    }
}
