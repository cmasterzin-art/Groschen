package com.azimulkabir.actua.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class BankSyncProviderStatusPlanTest {
    private val independent = listOf("simpleFin", "goCardless", "enableBanking", "akahu")

    private fun requested(server: Boolean, onDevice: Boolean?) =
        serverBankStatusProviders(server, onDevice).map { it.apiName }

    @Test fun unreadableDeviceRouteStillRefreshesAllFourIndependentProvidersWithoutCheckingPluggy() {
        assertEquals(independent, requested(true, null))
    }

    @Test fun serverPluggyIsCheckedOnlyWhenItsDeviceRouteIsKnownToBeOff() {
        assertEquals(independent, requested(true, true))
        assertEquals(listOf("pluggyai") + independent, requested(true, false))
    }

    @Test fun localBudgetsNeverReadServerConfiguration() {
        for (route in listOf(null, true, false)) assertEquals(emptyList<String>(), requested(false, route))
    }
}
