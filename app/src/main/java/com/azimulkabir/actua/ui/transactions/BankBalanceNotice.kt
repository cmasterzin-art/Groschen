package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.azimulkabir.actua.R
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

/** Text and button color on the notice's copper container, so the action reads in light and dark. */
internal fun bankNoticeContentColor(scheme: androidx.compose.material3.ColorScheme) = scheme.onTertiaryContainer

/** Says the bank reports another balance and offers a confirmed reconciliation adjustment for the gap. */
@Composable
fun BankBalanceNotice(
    account: Account,
    difference: Long,
    hideDecimalPlaces: Boolean,
    onMatchBank: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable(account.id) { mutableStateOf(false) }
    val (bank, groschen) = bankNoticeAmounts(account, difference)
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(
                stringResource(
                    R.string.bank_balance_differs,
                    formatMoneyCents(bank, hideDecimalPlaces),
                    formatMoneyCents(groschen, hideDecimalPlaces),
                ),
                color = bankNoticeContentColor(MaterialTheme.colorScheme),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (account.bankReportsUsedLimit) Text(
                stringResource(R.string.panel_card_adjust_warning),
                color = bankNoticeContentColor(MaterialTheme.colorScheme),
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(
                onClick = { confirming = true },
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                    contentColor = bankNoticeContentColor(MaterialTheme.colorScheme),
                ),
            ) { Text(stringResource(R.string.bank_balance_match), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            text = {
                Text(stringResource(
                    R.string.bank_balance_match_confirm,
                    formatMoneyCents(difference, hideDecimalPlaces, showPositiveSign = true, respectBalanceVisibility = false),
                ))
            },
            confirmButton = {
                TextButton(onClick = { confirming = false; onMatchBank() }) { Text(stringResource(R.string.bank_balance_match)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
