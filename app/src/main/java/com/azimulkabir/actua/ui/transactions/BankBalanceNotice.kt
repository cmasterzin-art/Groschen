package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
 * How far the account is from what its bank last reported (`balance_current` minus the Groschen
 * balance), or null when there is nothing to compare or nothing to fix. Both sides keep their sign,
 * so a card whose debt matches the bank has no difference.
 */
internal fun bankBalanceDifference(account: Account): Long? {
    if (account.bankSyncSource == null || account.closed) return null
    val bank = account.lastSyncedBalanceCents ?: return null
    return (bank - account.balanceCents).takeIf { it != 0L }
}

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
    val bank = account.balanceCents + difference
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(
                stringResource(
                    R.string.bank_balance_differs,
                    formatMoneyCents(bank, hideDecimalPlaces),
                    formatMoneyCents(account.balanceCents, hideDecimalPlaces),
                ),
                color = bankNoticeContentColor(MaterialTheme.colorScheme),
                style = MaterialTheme.typography.bodyMedium,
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
