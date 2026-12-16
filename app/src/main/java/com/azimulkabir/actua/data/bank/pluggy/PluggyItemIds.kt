package com.azimulkabir.actua.data.bank.pluggy

/** Item IDs typed by the user, separated by commas, spaces or line breaks. */
object PluggyItemIds {
    fun parse(raw: String): List<String> =
        raw.split(',', ' ', '\n', '\r', '\t').map(String::trim).filter(String::isNotEmpty).distinct()
}
