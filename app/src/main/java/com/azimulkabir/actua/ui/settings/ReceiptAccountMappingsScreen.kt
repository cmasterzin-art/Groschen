package com.azimulkabir.actua.ui.settings

import com.azimulkabir.actua.ui.theme.actuaButtonShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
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
import com.azimulkabir.actua.data.receipts.MatchableAccount
import com.azimulkabir.actua.data.receipts.ReceiptAccountMapping
import com.azimulkabir.actua.ui.components.ActuaGroupedItem
import com.azimulkabir.actua.ui.components.ActuaListRow
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.theme.Spacing

/**
 * Payment screenshot mappings for the open budget: words on a screenshot's payer and payment method rows and
 * the account they suggest. The first mapping that matches wins, so the order can be changed.
 */
@Composable
internal fun ReceiptAccountMappingsScreen(
    mappings: List<ReceiptAccountMapping>,
    accounts: List<MatchableAccount>,
    onChange: (List<ReceiptAccountMapping>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Index of the mapping being edited; -1 adds a new one.
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Int?>(null) }
    val accountNames = accounts.associate { it.id to it.name }
    Column(modifier.fillMaxSize()) {
        ActuaScreenHeader(title = stringResource(R.string.receipt_mappings_title), onBack = onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = floatingBarClearance() + Spacing.xl)) {
            item {
                Text(
                    stringResource(R.string.receipt_mappings_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm),
                )
            }
            if (mappings.isEmpty()) item {
                Text(
                    stringResource(R.string.receipt_mappings_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.md),
                )
            }
            itemsIndexed(mappings) { index, mapping ->
                ActuaGroupedItem(GroupPosition.of(index, mappings.size), dividerInset = Spacing.lg) {
                    ActuaListRow(
                        title = { Text(mapping.text, style = MaterialTheme.typography.bodyLarge) },
                        subtitle = {
                            val account = accountNames[mapping.accountId]
                            Text(
                                account ?: stringResource(R.string.receipt_mapping_missing_account),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (account == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailing = {
                            Row {
                                IconButton(onClick = { onChange(mappings.moved(index, index - 1)) }, enabled = index > 0) {
                                    Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.receipt_mapping_move_up, mapping.text))
                                }
                                IconButton(onClick = { onChange(mappings.moved(index, index + 1)) }, enabled = index < mappings.lastIndex) {
                                    Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.receipt_mapping_move_down, mapping.text))
                                }
                                IconButton(onClick = { deleting = index }) {
                                    Icon(Icons.Outlined.Delete, stringResource(R.string.receipt_mapping_delete, mapping.text))
                                }
                            }
                        },
                        onClick = { editing = index },
                    )
                }
            }
            item {
                FilledTonalButton(shape = actuaButtonShape(), 
                    onClick = { editing = -1 },
                    enabled = accounts.isNotEmpty(),
                    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(stringResource(R.string.receipt_mapping_add), Modifier.padding(start = Spacing.sm))
                }
            }
        }
    }

    editing?.let { index ->
        val current = mappings.getOrNull(index)
        MappingDialog(
            initial = current,
            accounts = accounts,
            onDismiss = { editing = null },
            onSave = { mapping ->
                onChange(if (current == null) mappings + mapping else mappings.toMutableList().also { it[index] = mapping })
                editing = null
            },
        )
    }
    deleting?.let { index ->
        val mapping = mappings.getOrNull(index)
        if (mapping == null) {
            deleting = null
        } else AlertDialog(
            onDismissRequest = { deleting = null },
            text = { Text(stringResource(R.string.receipt_mapping_delete_confirm, mapping.text)) },
            confirmButton = {
                TextButton(onClick = {
                    onChange(mappings.filterIndexed { i, _ -> i != index })
                    deleting = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

private fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    if (to !in indices) this else toMutableList().also { it.add(to, it.removeAt(from)) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MappingDialog(
    initial: ReceiptAccountMapping?,
    accounts: List<MatchableAccount>,
    onDismiss: () -> Unit,
    onSave: (ReceiptAccountMapping) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial?.text.orEmpty()) }
    var accountId by rememberSaveable { mutableStateOf(initial?.accountId?.takeIf { id -> accounts.any { it.id == id } }) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.receipt_mapping_add else R.string.receipt_mapping_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.receipt_mapping_text)) },
                    supportingText = { Text(stringResource(R.string.receipt_mapping_text_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = accounts.firstOrNull { it.id == accountId }?.name.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text(stringResource(R.string.receipt_mapping_account)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        accounts.forEach { account ->
                            DropdownMenuItem(
                                text = { Text(account.name) },
                                onClick = { accountId = account.id; expanded = false },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val id = accountId
            TextButton(
                enabled = text.isNotBlank() && id != null,
                onClick = { if (id != null) onSave(ReceiptAccountMapping(text.trim(), id)) },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
