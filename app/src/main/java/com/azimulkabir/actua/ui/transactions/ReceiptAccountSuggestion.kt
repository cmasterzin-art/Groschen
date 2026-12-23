package com.azimulkabir.actua.ui.transactions

import com.azimulkabir.actua.ui.theme.layoutAwareShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.receipts.MatchableAccount
import com.azimulkabir.actua.data.receipts.ParsedReceipt
import com.azimulkabir.actua.data.receipts.ReceiptAccountMapping
import com.azimulkabir.actua.data.receipts.ReceiptAccountMatch
import com.azimulkabir.actua.data.receipts.ReceiptAccountMatcher
import com.azimulkabir.actua.model.PickerChoices
import com.azimulkabir.actua.ui.theme.Spacing

/** A notice about the paying account: [text] is a string resource taking [argument]. */
internal data class ReceiptAccountNoticeText(val text: Int, val argument: String)

/**
 * Suggests the paying account from a scanned payment screen's payer and payment method rows. A clear match
 * selects that account through [onAccount]; otherwise the account is left as it is. Returns the notice to show
 * above the form (null when the screen named no payer or payment method), so the user checks the account
 * before saving. [excluded] is an account that cannot be chosen, such as a transfer's other side.
 */
internal fun suggestReceiptAccount(
    parsed: ParsedReceipt,
    accountChoices: PickerChoices,
    accountOptions: List<String>,
    mappings: List<ReceiptAccountMapping>,
    excluded: String?,
    onAccount: (String) -> Unit,
): ReceiptAccountNoticeText? {
    val offered = accountChoices.choices.filter { it.label in accountOptions && it.label != excluded }
    val match = ReceiptAccountMatcher.match(
        payer = parsed.payer,
        paymentMethods = parsed.paymentMethods,
        accounts = offered.map { MatchableAccount(it.id, it.label) },
        mappings = mappings,
    )
    return when (match) {
        ReceiptAccountMatch.NothingToMatch -> null
        is ReceiptAccountMatch.Matched -> {
            val label = offered.first { it.id == match.accountId }.label
            onAccount(label)
            ReceiptAccountNoticeText(R.string.receipt_account_matched, label)
        }
        is ReceiptAccountMatch.Unclear -> ReceiptAccountNoticeText(
            when (match.reason) {
                ReceiptAccountMatch.Reason.NoMatch -> R.string.receipt_account_no_match
                ReceiptAccountMatch.Reason.SeveralAccounts -> R.string.receipt_account_several_accounts
                ReceiptAccountMatch.Reason.SeveralSources -> R.string.receipt_account_several_sources
            },
            match.source,
        )
    }
}

/** A dismissible note above the form saying which account a payment screenshot suggested, or that it was unclear. */
@Composable
internal fun ReceiptAccountNotice(notice: ReceiptAccountNoticeText, onDismiss: () -> Unit) {
    Surface(
        shape = layoutAwareShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, contentDescription = null)
            Text(stringResource(notice.text, notice.argument), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(Spacing.md))
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.receipt_account_notice_dismiss))
            }
        }
    }
}
