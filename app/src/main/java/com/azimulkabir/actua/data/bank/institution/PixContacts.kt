package com.azimulkabir.actua.data.bank.institution

import java.security.MessageDigest
import java.time.LocalDate
import java.time.YearMonth

/** Money exchanged by Pix with one person or company. */
data class PixContact(
    /** A digest of the document or account. The document itself never leaves the stored bank row. */
    val key: String,
    val name: String,
    val maskedDocument: String?,
    val rows: List<PanelRow>,
    val recurring: PixRecurrence?,
) {
    val sentCents: Long get() = -rows.filter { it.amountCents < 0 }.sumOf { it.amountCents }
    val receivedCents: Long get() = rows.filter { it.amountCents > 0 }.sumOf { it.amountCents }

    fun since(start: LocalDate?): PixContact = copy(rows = rows.filter { start == null || it.date >= start })
}

/** A Pix that repeats every month. An observation about the past, not a scheduled payment. */
data class PixRecurrence(val dayOfMonth: Int, val lastCents: Long, val months: Int)

data class PixBook(
    val contacts: List<PixContact>,
    /** Pix without a document or account to tell people apart. Never grouped by name: two people can share one. */
    val unidentified: List<PanelRow>,
)

/** A category most of a contact's rows already have, offered for the ones without. */
data class CategorySuggestion(val categoryId: String, val categoryName: String, val rowIds: List<String>, val basedOn: Int)

object PixContacts {
    private val PIX = setOf(OperationKind.PIX_IN, OperationKind.PIX_OUT, OperationKind.PIX_QR)

    fun isPix(row: PanelRow) = row.reading.kind in PIX

    fun of(rows: List<PanelRow>): PixBook {
        val (known, unknown) = rows.filter(::isPix).partition { it.reading.partyKey != null }
        return PixBook(known.groupBy { it.reading.partyKey!! }.map { (key, list) ->
            val newest = list.sortedByDescending { it.date }
            PixContact(key, newest.firstNotNullOfOrNull { it.reading.counterparty } ?: newest.first().title, newest.firstNotNullOfOrNull { it.reading.maskedDocument },
                newest, recurrence(newest))
        }.sortedByDescending { it.sentCents + it.receivedCents }, unknown)
    }

    /** Three months in a row, one Pix each in the same direction, close in day and within 10% in value. */
    internal fun recurrence(rows: List<PanelRow>): PixRecurrence? = listOf(rows.filter { it.amountCents < 0 }, rows.filter { it.amountCents > 0 }).firstNotNullOfOrNull { side ->
        val months = side.groupBy { YearMonth.from(it.date) }
        val last = months.keys.maxOrNull() ?: return@firstNotNullOfOrNull null
        val run = generateSequence(last) { it.minusMonths(1) }.takeWhile { months[it]?.size == 1 }.map { months.getValue(it).single() }.toList()
        val values = run.map { kotlin.math.abs(it.amountCents) }
        val days = run.map { it.date.dayOfMonth }
        if (run.size >= 3 && days.max() - days.min() <= 5 && (values.max() - values.min()) * 10 <= values.max())
            PixRecurrence(days.sorted()[days.size / 2], run.first().amountCents, run.size) else null
    }

    /** At least two rows and three quarters of the categorized ones agree. Applied only when the user says so. */
    fun suggestion(contact: PixContact): CategorySuggestion? {
        val categorized = contact.rows.filter { it.transaction.categoryId != null }
        val (id, votes) = categorized.groupingBy { it.transaction.categoryId!! }.eachCount().maxByOrNull { it.value } ?: return null
        val open = contact.rows.filter { it.transaction.categoryId == null && it.transaction.transferId == null && !it.transaction.isParent }
        if (votes < 2 || votes * 4 < categorized.size * 3 || open.isEmpty()) return null
        return CategorySuggestion(id, categorized.first { it.transaction.categoryId == id }.transaction.categoryName ?: return null, open.map { it.id }, votes)
    }

    internal fun digest(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(8).joinToString("") { "%02x".format(it) }
}

/** The user's own reading of a row, as the synced preference [PREFERENCE_PREFIX]`<transaction id>`. */
object OperationAnswers {
    const val PREFERENCE_PREFIX = "groschen-operation-"

    /** Kinds a person can pick. The bank's text and fields stay as they came. */
    val CHOICES = listOf(
        OperationKind.PIX_OUT, OperationKind.PIX_IN, OperationKind.OWN_TRANSFER, OperationKind.APPLICATION, OperationKind.REDEMPTION, OperationKind.YIELD,
        OperationKind.DEBIT_PURCHASE, OperationKind.BOLETO, OperationKind.LOAN, OperationKind.REFUND, OperationKind.CASHBACK, OperationKind.FEE, OperationKind.SALARY, OperationKind.OTHER,
    )

    fun of(value: String?): OperationKind? = CHOICES.firstOrNull { it.name == value }
}
