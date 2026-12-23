package com.azimulkabir.actua.data.bank.institution

import com.azimulkabir.actua.data.bank.pluggy.PluggyApiClient
import com.azimulkabir.actua.data.bank.pluggy.PluggyFeed
import com.azimulkabir.actua.data.bank.pluggy.PluggyHttpException
import com.azimulkabir.actua.data.bank.pluggy.PluggyItem
import com.azimulkabir.actua.data.bank.pluggy.PluggySnapshots
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** A kind of data asked of the bank connection, one line of the diagnostics. */
enum class BankResource { ACCOUNTS, INVESTED_BALANCE, RESERVED_BALANCES, TRANSACTIONS, CARDS, BILLS, INVESTMENTS, INVESTMENT_MOVEMENTS, LOANS, CONSENTS }

/** How often a documented field came filled in. Holds no value, only its JSON type. */
data class FieldPresence(val name: String, val type: String?, val present: Int, val total: Int)

data class ResourceReport(
    val resource: BankResource,
    val state: DataState,
    val count: Int? = null,
    val httpStatus: Int? = null,
    val fields: List<FieldPresence> = emptyList(),
) {
    val missing: List<String> get() = fields.filter { it.total > 0 && it.present == 0 }.map { it.name }
}

data class ConnectionReport(
    val connectorName: String?,
    val connectorId: Int?,
    val institutionId: String?,
    val state: DataState,
    val status: String?,
    val executionStatus: String?,
    val bankUpdatedAt: Instant?,
    val nextUpdateAt: Instant?,
    val consentExpiresAt: Instant?,
    val staleProducts: List<String>,
    val resources: List<ResourceReport>,
    /** Documented `operationType` value → how many of the last rows carry it. */
    val operations: Map<String, Int>,
    /** How the two balance figures compare, without the figures. */
    val balanceShape: List<String>,
)

data class DiagnosticsReport(val at: Instant, val connections: List<ConnectionReport>)

/**
 * Asks Pluggy, read only, what each connection really delivers. The report never holds a value from
 * the bank: field names, JSON types and counts, and only for the fields and codes listed in
 * [BankDiagnosticsFields]. Anything else a bank sends is counted, not named.
 */
class BankDiagnostics(private val client: PluggyApiClient, private val now: () -> Instant = Instant::now) {
    fun run(itemIds: List<String>): DiagnosticsReport = DiagnosticsReport(now(), itemIds.map(::connection))

    private fun connection(itemId: String): ConnectionReport {
        val item = try {
            client.item(itemId)
        } catch (error: PluggyHttpException) {
            return ConnectionReport(null, null, null, if (error.status == 404) DataState.UNAVAILABLE else DataState.ERROR, null, null, null, null, null,
                emptyList(), listOf(ResourceReport(BankResource.ACCOUNTS, failure(error), httpStatus = error.status)), emptyMap(), emptyList())
        }
        val expired = item.needsRenewal(now())
        val resources = mutableListOf<ResourceReport>()
        val operations = sortedMapOf<String, Int>()
        val shape = mutableListOf<String>()
        var institution = Institutions.identify(BankIdentity(item.connectorId, item.connectorName))
        if (expired) {
            // After a consent ends every list comes back empty, which would read as "nothing there".
            BankResource.entries.mapTo(resources) { ResourceReport(it, DataState.CONSENT_EXPIRED) }
        } else {
            val (accounts, accountsReport) = ask(BankResource.ACCOUNTS, item) { client.accounts(itemId) }
            val (cards, banks) = accounts.partition { it.optString("type") == "CREDIT" }
            institution = institution ?: accounts.firstNotNullOfOrNull { PluggySnapshots.institution(it, item) }
            resources += accountsReport.copy(count = if (accountsReport.count == null) null else banks.size)
            resources += invested(accountsReport, banks, institution, shape)
            resources += reserved(accountsReport, banks)
            val from = now().minus(HISTORY_DAYS, ChronoUnit.DAYS).atOffset(ZoneOffset.UTC).toLocalDate().toString()
            val (rows, rowsReport) = ask(BankResource.TRANSACTIONS, item) { accounts.flatMap { client.transactions(it.optString("id"), from) } }
            resources += rowsReport
            rows.forEach { row ->
                val type = row.optString("operationType").takeIf { row.has("operationType") && !row.isNull("operationType") } ?: "NONE"
                operations.merge(if (type == "NONE" || type in BankDiagnosticsFields.OPERATIONS) type else "UNLISTED", 1, Int::plus)
            }
            resources += if (accountsReport.count == null) ResourceReport(BankResource.CARDS, accountsReport.state, httpStatus = accountsReport.httpStatus)
                else ResourceReport(BankResource.CARDS, if (cards.isEmpty()) DataState.EMPTY else DataState.AVAILABLE, cards.size,
                    fields = presence(BankResource.CARDS, cards))
            resources += if (cards.isEmpty()) ResourceReport(BankResource.BILLS, DataState.NOT_REPORTED)
                else ask(BankResource.BILLS, item) { cards.flatMap { client.bills(it.optString("id")) } }.second
            val (investments, investmentsReport) = ask(BankResource.INVESTMENTS, item) { client.investments(itemId) }
            resources += investmentsReport
            resources += if (investments.isEmpty()) ResourceReport(BankResource.INVESTMENT_MOVEMENTS, if (investmentsReport.count == null) investmentsReport.state else DataState.EMPTY)
                else ask(BankResource.INVESTMENT_MOVEMENTS, item) { investments.flatMap { client.investmentTransactions(it.optString("id")) } }.second
            resources += ask(BankResource.LOANS, item) { client.loans(itemId) }.second
            resources += ask(BankResource.CONSENTS, item) { client.consents(itemId) }.second
        }
        return ConnectionReport(
            connectorName = item.connectorName, connectorId = item.connectorId, institutionId = institution?.id,
            state = when {
                expired -> DataState.CONSENT_EXPIRED
                item.status == "OUTDATED" || item.staleProducts.isNotEmpty() ||
                    item.lastUpdatedAt?.let { ChronoUnit.HOURS.between(it, now()) >= 48 } == true -> DataState.STALE
                else -> DataState.AVAILABLE
            },
            status = item.status, executionStatus = item.executionStatus, bankUpdatedAt = item.lastUpdatedAt, nextUpdateAt = item.nextAutoSyncAt,
            consentExpiresAt = item.consentExpiresAt, staleProducts = item.staleProducts, resources = resources, operations = operations, balanceShape = shape,
        )
    }

    /** The invested figure is a field of the account: absent is "not reported", and an undocumented relation awaits validation. */
    private fun invested(accounts: ResourceReport, banks: List<JSONObject>, institution: Institution?, shape: MutableList<String>): ResourceReport {
        if (accounts.count == null) return accounts.copy(resource = BankResource.INVESTED_BALANCE, fields = emptyList())
        val balances = banks.map { PluggyFeed.bankBalance(it, institution, null) }.filter { it.investedCents != null }
        balances.mapTo(shape) {
            val invested = it.investedCents ?: 0
            when {
                invested == 0L -> "INVESTED_ZERO"
                it.availableCents == 0L -> "AVAILABLE_ZERO"
                invested == it.availableCents -> "EQUAL"
                invested > it.availableCents -> "INVESTED_ABOVE_AVAILABLE"
                else -> "INVESTED_BELOW_AVAILABLE"
            }
        }
        val state = when {
            balances.isEmpty() -> DataState.NOT_REPORTED
            balances.any { it.confidence == BalanceConfidence.ESTIMATED } -> DataState.AWAITING_VALIDATION
            else -> DataState.AVAILABLE
        }
        return ResourceReport(BankResource.INVESTED_BALANCE, state, balances.size)
    }

    private fun reserved(accounts: ResourceReport, banks: List<JSONObject>): ResourceReport {
        if (accounts.count == null) return accounts.copy(resource = BankResource.RESERVED_BALANCES, fields = emptyList())
        val data = banks.mapNotNull { it.optJSONObject("bankData") }
        val pots = data.flatMap { bank -> bank.optJSONArray("reservedBalances")?.let { a -> (0 until a.length()).mapNotNull(a::optJSONObject) }.orEmpty() }
        val said = data.any { it.has("hasReservedBalance") && !it.isNull("hasReservedBalance") }
        return ResourceReport(BankResource.RESERVED_BALANCES, when {
            pots.isNotEmpty() -> DataState.AWAITING_VALIDATION
            said -> DataState.EMPTY
            else -> DataState.NOT_REPORTED
        }, if (said || pots.isNotEmpty()) pots.size else null, fields = presence(BankResource.RESERVED_BALANCES, pots))
    }

    private fun ask(resource: BankResource, item: PluggyItem, read: () -> List<JSONObject>): Pair<List<JSONObject>, ResourceReport> = try {
        val found = read()
        val stale = item.staleProducts.any { BankDiagnosticsFields.product(it) == resource }
        found to ResourceReport(resource, if (stale) DataState.STALE else if (found.isEmpty()) DataState.EMPTY else DataState.AVAILABLE,
            found.size, fields = presence(resource, found))
    } catch (error: PluggyHttpException) {
        emptyList<JSONObject>() to ResourceReport(resource, failure(error), httpStatus = error.status)
    }

    /** 4xx refusals mean the connection does not offer the resource; anything else failed and says nothing about it. */
    private fun failure(error: PluggyHttpException) = if (error.status in setOf(400, 403, 404, 405, 501)) DataState.UNAVAILABLE else DataState.ERROR

    private fun presence(resource: BankResource, rows: List<JSONObject>): List<FieldPresence> =
        BankDiagnosticsFields.of(resource).map { path ->
            val values = rows.mapNotNull { value(it, path) }
            FieldPresence(path, values.firstOrNull()?.let(::type), values.size, rows.size)
        }

    private fun value(json: JSONObject, path: String): Any? {
        var current: Any? = json
        path.split('.').forEach { key -> current = (current as? JSONObject)?.opt(key)?.takeIf { it != JSONObject.NULL } }
        return current?.takeUnless { it is String && it.isBlank() || it is JSONArray && it.length() == 0 }
    }

    private fun type(value: Any): String = when (value) {
        is String -> "string"; is Number -> "number"; is Boolean -> "boolean"; is JSONArray -> "array"; else -> "object"
    }

    private companion object { const val HISTORY_DAYS = 60L }
}

/** The only names that may leave the device in a diagnostics file. All of them are in Pluggy's public documentation. */
object BankDiagnosticsFields {
    val OPERATIONS = setOf(
        "TED", "DOC", "PIX", "TRANSFERENCIA_MESMA_INSTITUICAO", "BOLETO", "CONVENIO_ARRECADACAO", "PACOTE_TARIFA_SERVICOS",
        "TARIFA_SERVICOS_AVULSOS", "FOLHA_PAGAMENTO", "DEPOSITO", "SAQUE", "CARTAO", "ENCARGOS_JUROS_CHEQUE_ESPECIAL",
        "RENDIMENTO_APLIC_FINANCEIRA", "PORTABILIDADE_SALARIO", "RESGATE_APLIC_FINANCEIRA", "OPERACAO_CREDITO", "OUTROS",
        "PAGAMENTO", "PAGAMENTO_FATURA", "TARIFA", "OPERACOES_CREDITO_CONTRATADAS_CARTAO", "ESTORNO", "CASHBACK",
    )
    val STATUSES = setOf("UPDATED", "UPDATING", "OUTDATED", "LOGIN_ERROR", "WAITING_USER_INPUT", "WAITING_USER_ACTION", "MERGING")
    val EXECUTIONS = setOf(
        "SUCCESS", "PARTIAL_SUCCESS", "ERROR", "MERGE_ERROR", "SITE_NOT_AVAILABLE", "CONNECTION_ERROR", "UNEXPECTED_ERROR", "USER_AUTHORIZATION_PENDING",
        "USER_AUTHORIZATION_NOT_GRANTED", "USER_AUTHORIZATION_EXPIRED", "USER_AUTHORIZATION_REVOKED", "ACCOUNT_LOCKED", "INVALID_CREDENTIALS",
    )
    private val PRODUCTS = mapOf(
        "accounts" to BankResource.ACCOUNTS, "creditCards" to BankResource.CARDS, "transactions" to BankResource.TRANSACTIONS,
        "investments" to BankResource.INVESTMENTS, "investmentsTransactions" to BankResource.INVESTMENT_MOVEMENTS, "loans" to BankResource.LOANS,
    )

    fun product(name: String): BankResource? = PRODUCTS[name]

    fun of(resource: BankResource): List<String> = when (resource) {
        BankResource.ACCOUNTS -> listOf("balance", "subtype", "bankData.closingBalance", "bankData.automaticallyInvestedBalance",
            "bankData.hasReservedBalance", "bankData.reservedBalances", "bankData.overdraftUsedLimit")
        BankResource.RESERVED_BALANCES -> listOf("name", "identification", "availableAmounts")
        BankResource.TRANSACTIONS -> listOf("operationType", "status", "type", "category", "providerId", "providerCode", "descriptionRaw", "merchant",
            "paymentData", "paymentData.paymentMethod", "paymentData.payer", "paymentData.receiver", "creditCardMetadata",
            "creditCardMetadata.installmentNumber", "creditCardMetadata.totalInstallments", "creditCardMetadata.totalAmount",
            "creditCardMetadata.purchaseDate", "creditCardMetadata.billId", "creditCardMetadata.billForecastDate")
        BankResource.CARDS -> listOf("balance", "creditData.creditLimit", "creditData.availableCreditLimit", "creditData.balanceCloseDate",
            "creditData.balanceDueDate", "creditData.minimumPayment", "creditData.brand", "creditData.level", "creditData.isLimitFlexible")
        BankResource.BILLS -> listOf("dueDate", "billClosingDate", "totalAmount", "minimumPaymentAmount", "allowsInstallments", "payments", "financeCharges")
        BankResource.INVESTMENTS -> listOf("name", "type", "subtype", "status", "balance", "amount", "amountProfit", "amountOriginal", "rate", "rateType",
            "fixedAnnualRate", "date", "dueDate")
        BankResource.INVESTMENT_MOVEMENTS -> listOf("type", "movementType", "date", "tradeDate", "amount", "netAmount", "quantity", "value")
        BankResource.LOANS -> listOf("type", "contractDate", "contractAmount", "dueDate", "installments", "payments")
        BankResource.CONSENTS -> listOf("products", "createdAt", "expiresAt", "revokedAt")
        BankResource.INVESTED_BALANCE -> emptyList()
    }
}

/** The file the user may share. Built only from [BankDiagnosticsFields] names, enum codes, counts and ages. */
object DiagnosticsExport {
    fun toJson(report: DiagnosticsReport, appVersion: String): JSONObject = JSONObject()
        .put("format", "groschen-diagnostics").put("version", 1).put("app", appVersion)
        .put("connections", JSONArray(report.connections.map { connection(it, report.at) }))

    private fun connection(it: ConnectionReport, at: Instant) = JSONObject()
        // The institution comes from Groschen's own list, never from text the provider sent.
        .put("institution", Institutions.byId(it.institutionId)?.id ?: "other")
        .put("state", it.state.name)
        .put("status", known(it.status, BankDiagnosticsFields.STATUSES))
        .put("execution", known(it.executionStatus, BankDiagnosticsFields.EXECUTIONS))
        .putOpt("hoursSinceBankUpdate", it.bankUpdatedAt?.let { t -> ChronoUnit.HOURS.between(t, at) })
        .putOpt("daysToConsentEnd", it.consentExpiresAt?.let { t -> ChronoUnit.DAYS.between(at, t) })
        .put("staleResources", JSONArray(it.staleProducts.mapNotNull(BankDiagnosticsFields::product).map { r -> r.name }))
        .put("balanceShape", JSONArray(it.balanceShape))
        .put("operationTypes", JSONObject(it.operations.filterKeys { key -> key in BankDiagnosticsFields.OPERATIONS || key == "NONE" || key == "UNLISTED" }))
        .put("resources", JSONArray(it.resources.map(::resource)))

    private fun resource(it: ResourceReport) = JSONObject().put("resource", it.resource.name).put("state", it.state.name)
        .putOpt("count", it.count).putOpt("http", it.httpStatus)
        .put("fields", JSONArray(it.fields.filter { field -> field.name in BankDiagnosticsFields.of(it.resource) }.map { field ->
            JSONObject().put("name", field.name).putOpt("type", field.type).put("present", field.present).put("total", field.total)
        }))

    private fun known(value: String?, allowed: Set<String>): String = if (value == null) "NONE" else if (value in allowed) value else "UNLISTED"
}
