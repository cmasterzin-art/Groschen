package com.azimulkabir.actua.data.bank.pluggy

/** Pluggy runs on the device for local budgets, even when a different budget has an Actual session. */
internal object PluggyRouting {
    fun useDevice(deviceConfigured: Boolean, serverConnected: Boolean, serverBackedBudget: Boolean): Boolean =
        !serverBackedBudget || deviceConfigured || !serverConnected
}
