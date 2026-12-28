package com.azimulkabir.actua.ui.navigation

import com.azimulkabir.actua.model.Account

/** An explicit ID wins even after a rename; a deleted ID must never fall back to its namesake. */
internal fun resolveRegisterAccount(accounts: List<Account>, id: String?, legacyName: String?): Account? =
    if (id != null) accounts.firstOrNull { it.id == id }
    else legacyName?.let { name -> accounts.singleOrNull { it.name == name } }
