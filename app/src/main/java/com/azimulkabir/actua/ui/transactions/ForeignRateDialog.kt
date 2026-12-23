package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import java.math.BigDecimal
import com.azimulkabir.actua.data.preferences.ForeignRatePreferences
import com.azimulkabir.actua.model.ForeignAmount
import com.azimulkabir.actua.ui.components.CurrencyDisplay

/**
 * Sets the foreign currency and rate the amount keypad converts with (issue #1377). It opens the first
 * time foreign entry is used and whenever the user changes the rate; the currency starts at the last one
 * used and the rate at that currency's last rate.
 */
@Composable
internal fun ForeignRateDialog(
    rates: ForeignRatePreferences,
    onDismiss: () -> Unit,
    onApply: (currency: String, rate: BigDecimal) -> Unit,
) {
    val startCurrency = remember { rates.lastCurrency.orEmpty() }
    var currency by remember { mutableStateOf(startCurrency) }
    var rate by remember { mutableStateOf(startCurrency.takeIf { it.isNotEmpty() }?.let(rates::rate).orEmpty()) }
    // A rate the user typed is kept when the currency changes; an untouched one follows the currency.
    var rateEdited by remember { mutableStateOf(false) }
    val code = ForeignAmount.normalizeCurrency(currency)
    val perUnit = ForeignAmount.parseDecimal(rate)?.takeIf { it.signum() > 0 }
    val valid = code != null && perUnit != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.amount_foreign_currency)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currency,
                    onValueChange = { value ->
                        currency = value.filter(Char::isLetter).take(3).uppercase(java.util.Locale.ROOT)
                        if (!rateEdited) {
                            rate = ForeignAmount.normalizeCurrency(currency)?.let(rates::rate).orEmpty()
                        }
                    },
                    label = { Text(stringResource(R.string.amount_foreign_currency_code)) },
                    placeholder = { Text(stringResource(R.string.amount_foreign_currency_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("foreignCurrency"),
                )
                OutlinedTextField(
                    value = rate,
                    onValueChange = {
                        rate = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(MAX_INPUT)
                        rateEdited = true
                    },
                    label = { Text(stringResource(R.string.amount_foreign_rate, code ?: "…", CurrencyDisplay.code)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().testTag("foreignRate"),
                )
                if (!valid) {
                    Text(
                        stringResource(R.string.amount_foreign_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    if (code != null && perUnit != null) {
                        rates.remember(code, perUnit.toPlainString())
                        onApply(code, perUnit)
                    }
                },
            ) { Text(stringResource(R.string.amount_foreign_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

/** Long enough for any real rate, short enough to keep the arithmetic small. */
private const val MAX_INPUT = 18
