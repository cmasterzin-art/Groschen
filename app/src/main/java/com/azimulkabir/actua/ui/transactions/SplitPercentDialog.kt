package com.azimulkabir.actua.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.model.SplitDivision
import com.azimulkabir.actua.ui.components.centsToInput
import com.azimulkabir.actua.ui.components.withCurrencySymbol
import java.math.BigDecimal

/**
 * Divides a split's [totalCents] across its [lineCount] lines by percentage (issue #1376). The fields start
 * at equal shares; each shows the amount its line will get, and Apply is enabled once they add up to 100.
 * [onApply] receives the line amounts, which the caller only puts in the form.
 */
@Composable
internal fun SplitPercentDialog(
    lineCount: Int,
    totalCents: Long,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onApply: (List<Long>) -> Unit,
) {
    val fields = remember(lineCount) {
        mutableStateListOf(*SplitDivision.evenPercentages(lineCount).map { it.stripTrailingZeros().toPlainString() }.toTypedArray())
    }
    val percents = fields.map { SplitDivision.parsePercent(it) ?: BigDecimal.ZERO }
    val amounts = SplitDivision.byPercentages(totalCents, percents)
    val sum = percents.fold(BigDecimal.ZERO, BigDecimal::add)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transaction_split_percent_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEachIndexed { index, value ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { fields[index] = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(8) },
                            label = { Text(stringResource(R.string.transaction_split_number, index + 1)) },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("splitPercent$index"),
                        )
                        Text(
                            amounts?.get(index)?.let { withCurrencySymbol(centsToInput(it), currencySymbol) } ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                        )
                    }
                }
                Text(
                    if (amounts != null) stringResource(R.string.transaction_split_percent_total, sum.stripTrailingZeros().toPlainString())
                    else stringResource(R.string.transaction_split_percent_must_total, sum.stripTrailingZeros().toPlainString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (amounts != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = amounts != null, onClick = { amounts?.let(onApply) }) {
                Text(stringResource(R.string.transaction_split_percent_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
