package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.Surface
import com.azimulkabir.actua.R
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.AttentionRow
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * How far the account is from what its bank last reported (`balance_current` minus the cleared
 * Groschen balance, as Actual's reconcile compares), or null when there is nothing to compare or
 * nothing to fix. Hand-entered rows stay uncleared until the bank posts them, so they never invite
 * an adjustment. Both sides keep their sign, so a card whose debt matches the bank has no difference.
 */
internal fun bankBalanceDifference(account: Account): Long? {
    if (account.bankSyncSource == null || account.closed) return null
    val bank = account.lastSyncedBalanceCents ?: return null
    return (bank - account.clearedCents).takeIf { it != 0L }
}

/** (bank figure, cleared Groschen figure) the notice states for [difference]. */
internal fun bankNoticeAmounts(account: Account, difference: Long): Pair<Long, Long> =
    (account.clearedCents + difference) to account.clearedCents

/** Says the bank reports another balance and offers a confirmed reconciliation adjustment for the gap. */
@Composable
fun BankBalanceNotice(
    account: Account,
    difference: Long,
    hideDecimalPlaces: Boolean,
    onMatchBank: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable(account.id, difference, BalanceVisibility.hidden) { mutableStateOf(false) }
    val (bank, groschen) = bankNoticeAmounts(account, difference)
    // An attention line on a white sheet: it waits for the user, it is not an alarm.
    Surface(modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(bottom = Spacing.md)) {
            AttentionRow(
            stringResource(R.string.bank_balance_differs, formatMoneyCents(bank, hideDecimalPlaces), formatMoneyCents(groschen, hideDecimalPlaces)),
            if (account.bankReportsUsedLimit) stringResource(R.string.panel_card_adjust_warning) else null,
            )
            SheetAction(onClick = { confirming = true }, modifier = Modifier.padding(start = 50.dp)) { Text(stringResource(R.string.bank_balance_match)) }
        }
    }
    if (confirming) {
        var revealed by rememberReconciliationReveal(account.id)
        val canReview = !BalanceVisibility.hidden || revealed
        AlertDialog(
            onDismissRequest = { confirming = false },
            text = {
                if (!canReview) Text(stringResource(R.string.g080_reconcile_privacy_hint))
                else Text(stringResource(
                    R.string.bank_balance_match_confirm,
                    formatMoneyCents(difference, hideDecimalPlaces = false, showPositiveSign = true, respectBalanceVisibility = false),
                ))
            },
            confirmButton = {
                if (!canReview) TextButton(onClick = { revealed = true }) { Text(stringResource(R.string.g080_reconcile_reveal)) }
                else TextButton(onClick = { confirming = false; onMatchBank() }) { Text(stringResource(R.string.bank_balance_match)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
