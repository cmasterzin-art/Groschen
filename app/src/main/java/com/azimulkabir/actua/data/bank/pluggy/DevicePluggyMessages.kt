package com.azimulkabir.actua.data.bank.pluggy

/** What a failed device-side Pluggy download tells the user; the repository passes translated text. */
data class DevicePluggyMessages(
    val rejected: String = "Pluggy rejected the Client ID or Client Secret.",
    val accountMissing: String = "This account no longer exists in Meu Pluggy. Link it again.",
    val unreachable: String = "Pluggy could not be reached. Try again later.",
    val refused: (status: Int) -> String = { "Pluggy refused the request (HTTP $it)." },
    val invalidResponse: String = "Groschen could not read the response from Pluggy.",
)
