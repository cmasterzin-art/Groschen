package com.azimulkabir.actua.data.importing

import android.util.JsonReader
import android.util.JsonToken
import com.azimulkabir.actua.data.schedules.DayDate
import java.io.StringReader
import java.time.LocalDate

internal object StatementAiRows {
    const val MAX_ROWS_PER_PAGE = 100
    private const val MAX_TEXT_LENGTH = 500
    private val amountPattern = Regex("[0-9]{1,12}(\\.[0-9]{1,2})?")
    private val datePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
    private val fields = setOf("date", "payee", "amount", "direction", "note")

    /** Malformed JSON or a response exceeding the row cap invalidates the entire page. */
    fun parse(raw: String, precedingRows: Int): ImportParseResult? = runCatching {
        val candidates = mutableListOf<ImportCandidate>()
        val problems = mutableListOf<ImportProblem>()
        JsonReader(StringReader(raw)).use { reader ->
            reader.beginArray()
            var index = 0
            while (reader.hasNext()) {
                require(index < MAX_ROWS_PER_PAGE)
                val sourceRow = precedingRows + ++index
                val candidate = reader.readRow(sourceRow)
                if (candidate == null) problems += ImportProblem(sourceRow, ImportProblemCode.ROW_COULD_NOT_BE_PARSED)
                else candidates += candidate
            }
            reader.endArray()
            require(reader.peek() == JsonToken.END_DOCUMENT)
        }
        ImportParseResult(candidates, problems)
    }.getOrNull()

    private fun JsonReader.readRow(sourceRow: Int): ImportCandidate? {
        if (peek() != JsonToken.BEGIN_OBJECT) {
            skipValue()
            return null
        }
        val values = mutableMapOf<String, String?>()
        var valid = true
        beginObject()
        while (hasNext()) {
            val name = nextName()
            when {
                name !in fields || name in values -> {
                    valid = false
                    skipValue()
                }
                peek() == JsonToken.STRING -> {
                    val value = nextString()
                    if (value.length > MAX_TEXT_LENGTH || value.any(Char::isISOControl)) valid = false
                    values[name] = value
                }
                name == "note" && peek() == JsonToken.NULL -> {
                    nextNull()
                    values[name] = null
                }
                else -> {
                    valid = false
                    skipValue()
                }
            }
        }
        endObject()
        if (!valid) return null
        return candidate(values, sourceRow)
    }

    private fun candidate(values: Map<String, String?>, sourceRow: Int): ImportCandidate? {
        val dateText = values["date"]?.takeIf(datePattern::matches) ?: return null
        val date = runCatching { LocalDate.parse(dateText) }.getOrNull()?.takeIf { it.year > 0 } ?: return null
        val amount = values["amount"]?.takeIf(amountPattern::matches) ?: return null
        val cents = amount.toBigDecimal().movePointRight(2).longValueExact()
        if (cents == 0L) return null
        val signedCents = when (values["direction"]) {
            "inflow" -> cents
            "outflow" -> -cents
            else -> return null
        }
        val payee = values["payee"]?.trim()?.takeIf(String::isNotEmpty) ?: return null
        return ImportCandidate(
            sourceRow, DayDate.from(date).yyyymmdd, payee, values["note"].orEmpty().trim(), signedCents,
            sourceLabel = "Statement",
        )
    }
}
