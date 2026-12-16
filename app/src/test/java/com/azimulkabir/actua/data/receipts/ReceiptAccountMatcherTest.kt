package com.azimulkabir.actua.data.receipts

import com.azimulkabir.actua.data.receipts.ReceiptAccountMatch.Matched
import com.azimulkabir.actua.data.receipts.ReceiptAccountMatch.Reason
import com.azimulkabir.actua.data.receipts.ReceiptAccountMatch.Unclear
import org.junit.Assert.assertEquals
import org.junit.Test

/** Synthetic accounts and payment details only (#1861). */
class ReceiptAccountMatcherTest {
    private val accounts = listOf(
        MatchableAccount("a", "示例银行-示例甲"),
        MatchableAccount("b", "示例银行-示例乙"),
        MatchableAccount("c", "其他银行 5678"),
        MatchableAccount("d", "微信零钱"),
    )

    private fun match(payer: String?, vararg methods: String, mappings: List<ReceiptAccountMapping> = emptyList()) =
        ReceiptAccountMatcher.match(payer, methods.toList(), accounts, mappings)

    @Test fun payerAndBankPickOneOfTwoPeoplesAccounts() {
        assertEquals(Matched("a", byMapping = false), match("示例甲", "示例银行 (1234)"))
        assertEquals(Matched("b", byMapping = false), match("示例乙", "示例银行储蓄卡(1234)"))
    }

    @Test fun theBankAloneIsAmbiguousWhenTwoAccountsShareIt() {
        assertEquals(Unclear(Reason.SeveralAccounts, "示例银行(1234)"), match(null, "示例银行(1234)"))
        // A payer that names neither account cannot decide between them.
        assertEquals(Reason.SeveralAccounts, (match("示例丙", "示例银行") as Unclear).reason)
    }

    @Test fun cardDigitsOrAWalletNameMatchAnAccount() {
        assertEquals(Matched("c", byMapping = false), match(null, "其他银行信用卡 尾号5678"))
        assertEquals(Matched("c", byMapping = false), match(null, "某银行(5678)"))
        assertEquals(Matched("d", byMapping = false), match(null, "零钱"))
    }

    @Test fun nothingMatchingLeavesTheAccountForTheUser() {
        assertEquals(Unclear(Reason.NoMatch, "未知银行(9999)"), match(null, "未知银行(9999)"))
    }

    @Test fun onlyAPayerMatchesByName() {
        assertEquals(Reason.SeveralAccounts, (match("示例", ) as Unclear).reason)
        assertEquals(Matched("a", byMapping = false), match("示例甲"))
    }

    @Test fun severalFundingSourcesAreNeverGuessed() {
        assertEquals(Reason.SeveralSources, (match("示例甲", "零钱", "示例银行(1234)") as Unclear).reason)
        assertEquals(Reason.SeveralSources, (match(null, "组合支付") as Unclear).reason)
    }

    @Test fun noPayerOrMethodMatchesNothing() {
        assertEquals(ReceiptAccountMatch.NothingToMatch, match(null))
    }

    @Test fun mappingsComeFirstInTheirOrderAndNeedEveryWord() {
        val mappings = listOf(
            ReceiptAccountMapping("示例乙 1234", "b"),
            ReceiptAccountMapping("1234", "c"),
        )
        assertEquals(Matched("b", byMapping = true), match("示例乙", "示例银行(1234)", mappings = mappings))
        assertEquals(Matched("c", byMapping = true), match("示例甲", "示例银行(1234)", mappings = mappings))
        // A mapping whose account no longer exists is skipped.
        assertEquals(
            Matched("a", byMapping = false),
            match("示例甲", "示例银行(1234)", mappings = listOf(ReceiptAccountMapping("示例甲", "gone"))),
        )
    }

    @Test fun mappingWordsIgnoreCaseSpacingAndPunctuation() {
        val mappings = listOf(ReceiptAccountMapping("example bank  1234", "c"))
        assertEquals(Matched("c", byMapping = true), match(null, "Example-Bank (1234)", mappings = mappings))
    }
}
