package com.azimulkabir.actua.ui.transactions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.azimulkabir.actua.ui.components.BalanceVisibility

/** Consent is local, never saved or written to preferences, and expires when leaving the app. */
@Composable
internal fun rememberReconciliationReveal(accountId: String): MutableState<Boolean> {
    val reveal = remember(accountId, BalanceVisibility.hidden) { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, reveal) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) reveal.value = false
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return reveal
}
