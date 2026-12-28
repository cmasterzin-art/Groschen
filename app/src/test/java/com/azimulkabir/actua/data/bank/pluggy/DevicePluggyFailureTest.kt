package com.azimulkabir.actua.data.bank.pluggy

import com.azimulkabir.actua.data.bank.BankSyncService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class DevicePluggyFailureTest {
    private val messages = DevicePluggyMessages(
        rejected = "rejected", accountMissing = "missing", unreachable = "unreachable", refused = { "refused $it" },
    )

    private fun classify(error: Throwable) = BankSyncService.devicePluggyFailure(error, messages).let { it.status to it.problem }

    @Test fun httpErrorsAreNotNetworkBlips() {
        assertFalse(IOException::class.java.isAssignableFrom(PluggyHttpException::class.java))
    }

    @Test fun missingAccountIsStoredAsAccountMissing() {
        assertEquals("account-missing" to "missing", classify(PluggyHttpException(404)))
    }

    @Test fun otherClientErrorsFail() {
        assertEquals("failed" to "refused 400", classify(PluggyHttpException(400)))
    }

    @Test fun serverErrorsAndRateLimitsAreTransient() {
        assertEquals(null to "unreachable", classify(PluggyHttpException(503)))
        assertEquals(null to "unreachable", classify(PluggyHttpException(429)))
    }

    @Test fun transportFailuresAreTransientAndTranslated() {
        assertEquals(null to "unreachable", classify(IOException("Unable to resolve host api.pluggy.ai")))
        assertEquals(null to "unreachable", classify(SocketTimeoutException("timeout")))
    }

    @Test fun unexpectedResponseDoesNotCopyFinancialDataToTheProblemOrHistory() {
        assertEquals(null to messages.invalidResponse, classify(IllegalStateException("synthetic-private-payload")))
    }

    @Test fun rejectedCredentialsFail() {
        assertEquals("failed" to "rejected", classify(PluggyCredentialsRejected()))
    }
}
