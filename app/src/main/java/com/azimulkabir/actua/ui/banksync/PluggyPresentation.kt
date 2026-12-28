package com.azimulkabir.actua.ui.banksync

/** An unsuccessful Item does not discard the available accounts in another Item or profile. */
internal fun DiscoveryState.needsPluggyDiscoveryRetry(): Boolean = when (this) {
    is DiscoveryState.Error, is DiscoveryState.Pending -> true
    is DiscoveryState.Available -> problems.isNotEmpty()
    DiscoveryState.Idle, DiscoveryState.Loading -> false
}

/** Imported Actual budgets may have no date or malformed metadata. Never display it verbatim. */
internal fun recordedBankSyncMillis(raw: String?): Long? =
    raw?.trim()?.toLongOrNull()?.takeIf { it in 1L..253402300799999L } // last millisecond of 9999 UTC
