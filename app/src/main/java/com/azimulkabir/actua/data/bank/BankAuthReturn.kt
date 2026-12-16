package com.azimulkabir.actua.data.bank

import android.net.Uri

/**
 * The link a bank sync server's last page opens once the user has authorized a bank in the browser
 * (upstream #9599). The server only knows Actual's `actualbudget://localhost` address, which carries no
 * data: nothing in it is ever read, so there is no token, state or account to leak or spoof. Opening it
 * only brings Actua back and, for GoCardless, continues the account check that "Check accounts" runs.
 */
object BankAuthReturn {
    const val ACTION = "com.azimulkabir.actua.action.BANK_AUTH_RETURN"

    private const val SCHEME = "actualbudget"
    private const val HOST = "localhost"

    fun isReturnLink(scheme: String?, host: String?): Boolean =
        SCHEME.equals(scheme, ignoreCase = true) && HOST.equals(host, ignoreCase = true)

    fun isReturnLink(uri: Uri?): Boolean = uri != null && isReturnLink(uri.scheme, uri.host)
}
