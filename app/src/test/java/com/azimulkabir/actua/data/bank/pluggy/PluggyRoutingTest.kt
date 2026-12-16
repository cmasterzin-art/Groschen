package com.azimulkabir.actua.data.bank.pluggy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PluggyRoutingTest {
    @Test fun credentialsOnDeviceAlwaysUseTheDevice() {
        assertTrue(PluggyRouting.useDevice(deviceConfigured = true, serverConnected = true, serverBackedBudget = true))
        assertTrue(PluggyRouting.useDevice(deviceConfigured = true, serverConnected = false, serverBackedBudget = true))
    }

    @Test fun noServerUsesTheDevice() {
        assertTrue(PluggyRouting.useDevice(deviceConfigured = false, serverConnected = false, serverBackedBudget = true))
    }

    @Test fun serverWithoutDeviceCredentialsKeepsTheServer() {
        assertFalse(PluggyRouting.useDevice(deviceConfigured = false, serverConnected = true, serverBackedBudget = true))
    }

    @Test fun localBudgetNeverUsesASessionLeftByAnotherBudget() {
        assertTrue(PluggyRouting.useDevice(deviceConfigured = false, serverConnected = true, serverBackedBudget = false))
        assertTrue(PluggyRouting.useDevice(deviceConfigured = true, serverConnected = true, serverBackedBudget = false))
    }
}
