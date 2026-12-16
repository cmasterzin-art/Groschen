package com.azimulkabir.actua.data.bank.pluggy

/** Pluggy runs on the device once credentials are saved here, or whenever no Actual server is connected. */
internal object PluggyRouting {
    fun useDevice(deviceConfigured: Boolean, serverConnected: Boolean): Boolean = deviceConfigured || !serverConnected
}
