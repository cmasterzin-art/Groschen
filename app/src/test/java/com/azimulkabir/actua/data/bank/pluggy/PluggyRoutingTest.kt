package com.azimulkabir.actua.data.bank.pluggy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PluggyRoutingTest {
    @Test fun credentialsOnDeviceAlwaysUseTheDevice() {
        assertTrue(PluggyRouting.useDevice(deviceConfigured = true, serverConnected = true))
        assertTrue(PluggyRouting.useDevice(deviceConfigured = true, serverConnected = false))
    }

    @Test fun noServerUsesTheDevice() {
        assertTrue(PluggyRouting.useDevice(deviceConfigured = false, serverConnected = false))
    }

    @Test fun serverWithoutDeviceCredentialsKeepsTheServer() {
        assertFalse(PluggyRouting.useDevice(deviceConfigured = false, serverConnected = true))
    }
}
