package com.azimulkabir.actua.ui.bankpanel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.SheetAction
import com.azimulkabir.actua.data.bank.institution.PixBook
import com.azimulkabir.actua.data.bank.institution.PixContact
import com.azimulkabir.actua.data.bank.institution.PixContacts
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.Spacing
import java.time.LocalDate

const val PIX_CONTACTS_TAG = "pix_contacts"

private enum class PixPeriod(val label: Int, val days: Long?) {
    MONTH(R.string.pot_range_month, 30), QUARTER(R.string.pot_range_quarter, 91), YEAR(R.string.pot_range_year, 365), ALL(R.string.pot_range_all, null),
}

/** Pix by person or company, told apart by document or account and never by name. */
@Composable
fun PixContactsScreen(book: PixBook, today: LocalDate, hideDecimals: Boolean, actions: BankPanelActions, onOpenRow: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    var periodName by rememberSaveable { mutableStateOf(PixPeriod.ALL.name) }
    val start = PixPeriod.valueOf(periodName).days?.let(today::minusDays)
    Column(modifier.fillMaxSize().testTag(PIX_CONTACTS_TAG)) {
        ActuaScreenHeader(title = stringResource(R.string.pix_title), onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.screenHorizontal, end = Spacing.screenHorizontal, bottom = floatingBarClearance() + Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item("period") {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixPeriod.entries.forEach { FilterChip(selected = it.name == periodName, onClick = { periodName = it.name }, label = { Text(stringResource(it.label)) }) }
                }
            }
            items(book.contacts.filter { it.since(start).rows.isNotEmpty() }, key = { it.key }) { ContactCard(it, start, hideDecimals, actions, onOpenRow) }
            val others = book.unidentified.filter { start == null || it.date >= start }
            if (others.isNotEmpty()) item("unidentified") {
                PanelCard {
                    PanelTitle(stringResource(R.string.pix_unidentified))
                    PanelNote(stringResource(R.string.pix_unidentified_note))
                    others.take(30).forEach { row -> StatementLine(row, hideDecimals) { onOpenRow(row.id) } }
                }
            }
        }
    }
}

@Composable
private fun ContactCard(whole: PixContact, start: LocalDate?, hideDecimals: Boolean, actions: BankPanelActions, onOpenRow: (String) -> Unit) {
    var open by rememberSaveable(whole.key) { mutableStateOf(false) }
    val contact = whole.since(start)
    PanelCard(onClick = { open = !open }) {
        PanelTitle(contact.name)
        contact.maskedDocument?.let { PanelNote(it) }
        Text(stringResource(R.string.pix_summary, formatMoneyCents(contact.sentCents, hideDecimals), formatMoneyCents(contact.receivedCents, hideDecimals)))
        whole.recurring?.let { PanelNote(stringResource(R.string.pix_recurring, it.dayOfMonth)) }
        if (open) {
            PixContacts.suggestion(whole)?.let { suggestion ->
                SheetAction(onClick = { actions.onCategorize(suggestion.rowIds, suggestion.categoryId) }) { Text(stringResource(R.string.pix_suggest, suggestion.categoryName, suggestion.rowIds.size)) }
            }
            contact.rows.take(30).forEach { row -> StatementLine(row, hideDecimals) { onOpenRow(row.id) } }
        }
    }
}
