package com.azimulkabir.actua.data.bank

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class BankSyncDownloadFailureTest {
    @Test fun readTimeoutIsReportedAsTimedOutLikeActual() {
        val failure = BankSyncService.downloadFailure(SocketTimeoutException("Read timed out"))

        assertEquals("timed-out", failure.status)
        assertEquals("the bank took too long to respond. Try syncing again.", failure.problem)
    }

    @Test fun wrappedReadTimeoutIsStillATimeout() {
        assertEquals("timed-out", BankSyncService.downloadFailure(IOException("sync", SocketTimeoutException())).status)
    }

    @Test fun otherErrorsKeepTheirMessageAndAreStoredAsFailed() {
        val failure = BankSyncService.downloadFailure(IllegalStateException("This Actual server does not support GoCardless bank sync."))

        assertEquals("failed", failure.status)
        assertEquals("This Actual server does not support GoCardless bank sync.", failure.problem)
    }
}

class SimpleFinCentsAndServerDownTest {
    @Test fun amountsWithAnyNumberOfDecimalsAreReadAsCents() {
        assertEquals(1_200L, BankSyncService.simpleFinCents("12"))
        assertEquals(1_250L, BankSyncService.simpleFinCents("12.5"))
        assertEquals(1_225L, BankSyncService.simpleFinCents("12.250"))
        assertEquals(1_234L, BankSyncService.simpleFinCents("12.34"))
        assertEquals(-350L, BankSyncService.simpleFinCents("-3.5"))
        assertEquals(null, BankSyncService.simpleFinCents("n/a"))
    }

    @Test fun simpleFinBeingDownIsServerDownNotAFailedLink() {
        val failure = BankSyncService.downloadFailure(
            com.azimulkabir.actua.data.network.BankSyncProviderException("There was an error communicating with SimpleFIN.", "server-down"),
        )
        assertEquals("server-down", failure.status)
        assertEquals("SimpleFIN could not be reached or is down for maintenance. Please try again later.", failure.problem)
    }

    @Test fun otherProviderErrorsKeepTheirStatus() {
        val failure = BankSyncService.downloadFailure(
            com.azimulkabir.actua.data.network.BankSyncProviderException("Token no longer valid", "reauth-required"),
        )
        assertEquals("reauth-required", failure.status)
    }
}
