# Groschen — Conexão bancária direta pelo Pluggy — Plano de implementação

> **Para agentes:** SUB-SKILL OBRIGATÓRIA: use superpowers:subagent-driven-development ou superpowers:executing-plans para executar este plano tarefa por tarefa. Os passos usam caixas (`- [ ]`) para acompanhamento.

**Objetivo:** o Groschen baixa os lançamentos das contas e cartões direto da API do Pluggy (Meu Pluggy, uso pessoal), sem servidor Actual.

**Arquitetura:** o app já tem a sincronização bancária do Pluggy via servidor: ele pede ao servidor um JSON "normalizado" e o lê com `parseSingleBankSyncDownload` / `parsePluggyAiAccounts` (`ActualServerClient.kt`). O caminho novo chama `api.pluggy.ai` no aparelho e **monta esse mesmo JSON** com uma tradução da conversão do servidor Actual (`packages/sync-server/src/app-pluggyai/app-pluggyai.ts`, MIT). Depois disso, nada muda: o mesmo leitor, `BankSyncService`, regras, deduplicação e writers. Um `PluggyAiSource` escolhe entre "aparelho" e "servidor".

**Desvio do design (decidido aqui):** em vez de uma tela nova em Ajustes, as credenciais são coladas na seção Pluggy que já existe em Contas → Adicionar conta → Configurar sincronização bancária, que já tem os campos Client ID, Client Secret e Item IDs e a vinculação de contas. Menos código duplicado; o design deixou o layout a cargo de quem constrói.

**Tecnologia:** Kotlin 2.5, OkHttp 4.12 + `org.json`, WorkManager, JUnit 4 + MockWebServer (JVM), AndroidJUnit4.

**Design:** `docs/superpowers/specs/2026-12-16-groschen-pluggy-direto-design.md`. Regras de dados: `AGENTS.md`.

## Restrições globais

- Branch `pluggy-direto`. Não mesclar em `main`.
- Formato do Actual intacto: centavos `Long`, datas `YYYYMMDD`, escritas só pelos writers e `applyLocalMessages`.
- Contas vinculadas usam `account_sync_source = 'pluggyai'` e o `account_id` do Pluggy, como o Actual.
- Client Secret só no aparelho, criptografado com Android Keystore; Client ID e Item IDs em preferências do aparelho. Arquivo de preferências novo: `groschen_pluggy`. Nunca em log, `DiagnosticsLog`, backup de ajustes ou backup do Android.
- Rede só para `https://api.pluggy.ai`. Sem bibliotecas novas.
- Diagnóstico: só método, forma do caminho, status e tempo (padrão `DiagnosticsLog.http`), nunca corpo, ids de conta ou valores.
- Testes com dados sintéticos. Nada de conta real.
- Textos novos nos 9 idiomas (lint: tradução ausente é erro).
- Crédito ao código do Actual (MIT, James Long e colaboradores) em `NOTICE.md`.
- Validação: `./gradlew --max-workers=2 assembleDebug testInstrumentedUnitTest lintDebug compileInstrumentedAndroidTestKotlin` (com `JAVA_HOME=/opt/jdk25 ANDROID_HOME=/opt/android-sdk`). Sem emulador: androidTests só compilam; dizer isso.

## Referência da API do Pluggy (conferir em docs.pluggy.ai no início da Tarefa 3)

- `POST /auth` `{"clientId","clientSecret"}` → `{"apiKey"}` (vale ~2 h). Demais chamadas com cabeçalho `X-API-KEY`.
- `GET /accounts?itemId=…` → `{"results":[Account]}`; `GET /accounts/{id}` → `Account` (`id, type: BANK|CREDIT, name, balance, currencyCode, owner, taxNumber, bankData{closingBalance, automaticallyInvestedBalance}, itemId, updatedAt`).
- `GET /transactions?accountId=…&from=YYYY-MM-DD&pageSize=500&page=N` → `{"page","totalPages","results":[Transaction]}`.
- `GET /items/{id}` → `{"status": UPDATED|UPDATING|LOGIN_ERROR|OUTDATED|WAITING_USER_INPUT, "connector":{"name"}}`.

## Foco da revisão

1. **Cartão de crédito:** no Pluggy compra em cartão vem positiva; no Groschen tem que ser saída. Saldo inicial do cartão negativo. Teste na Tarefa 2.
2. **Parcelas:** a 3ª parcela de uma compra de 31/01 cai em 31/03 e a 2ª em 28 ou 29/02, não em 03/03. Teste na Tarefa 2.
3. **Chave do Pluggy expirada no meio da sincronização:** renova uma vez e segue; não marca a conta como quebrada. Teste na Tarefa 3.
4. **Consentimento vencido no Meu Pluggy:** a conta mostra "renove no Meu Pluggy" com o nome do banco, e os outros bancos continuam sincronizando. Teste na Tarefa 5.
5. **Orçamento local sem servidor com conta de outro provedor** (ex.: veio de um backup): essa conta falha com mensagem clara e as do Pluggy sincronizam. Teste na Tarefa 5.

---

### Task 1: Leitores do feed como funções puras

**Files:**
- Create: `app/src/main/java/com/azimulkabir/actua/data/network/BankSyncFeedParsing.kt`
- Modify: `app/src/main/java/com/azimulkabir/actua/data/network/ActualServerClient.kt`
- Test: `app/src/test/java/com/azimulkabir/actua/data/network/BankSyncFeedParsingTest.kt`

**Interfaces:**
- Produces: `internal object BankSyncFeedParsing { fun singleDownload(root: JSONObject, accountId: String): BankSyncDownload; fun pluggyAccounts(root: JSONObject): ProviderAccountsResult }`. `ActualServerClient.parseSingleBankSyncDownload` e `parsePluggyAiAccounts` passam a delegar (assinaturas iguais; `ActualServerGoCardlessTest` continua passando).

- [ ] **Passo 1:** teste `BankSyncFeedParsingTest`:
  - `singleDownloadReadsPluggyShape`: `{"status":"ok","data":{"startingBalance":-12345,"transactions":{"all":[{"booked":true,"date":"2026-12-10","payeeName":"Padaria","notes":"PADARIA X","transactionAmount":{"amount":-12.5,"currency":"BRL"},"transactionId":"t1"}]}}}` → `BankSyncDownload("acc", [BankSyncTransaction(financialId="t1", date=20261210, amountCents=-1250, payeeName="Padaria", notes="PADARIA X", booked=true, …)], "ok", balanceCents=-12345)` (comparar campo a campo; `rawJson` não nulo).
  - `singleDownloadReportsDataError`: `{"data":{"error":"boom"}}` → status `"failed"`, problem `"boom"`, sem lançamentos.
  - `pluggyAccountsLabelsBankAndCard`: uma conta `BANK` com `taxNumber` e uma `CREDIT` com `owner` → nomes `"<name> - <taxNumber>"` e `"<name> - <owner>"`, `bankId == id`.
- [ ] **Passo 2:** rodar `./gradlew --max-workers=2 testInstrumentedUnitTest --tests '*BankSyncFeedParsingTest'`. Esperado: FALHA (referência não resolvida).
- [ ] **Passo 3:** mover o corpo das duas funções (e os auxiliares privados que usam: `parseBankSyncRows`, `providerError`, `startingBalance`, `optionalString`, `amountToInteger`, `bankSyncStatus`) para `BankSyncFeedParsing`, sem mudar comportamento; `ActualServerClient` delega.
- [ ] **Passo 4:** rodar o teste novo e `--tests '*ActualServer*'`. Esperado: PASSA.
- [ ] **Passo 5:** commit `refactor(bank): leitores do feed bancário como funções puras`.

### Task 2: Conversão do Pluggy (tradução do servidor Actual)

**Files:**
- Create: `app/src/main/java/com/azimulkabir/actua/data/bank/pluggy/PluggyFeed.kt`
- Test: `app/src/test/java/com/azimulkabir/actua/data/bank/pluggy/PluggyFeedTest.kt`

**Interfaces:**
- Consumes: `BankSyncFeedParsing` (Tarefa 1).
- Produces: `internal object PluggyFeed { fun transactionsResponse(account: JSONObject, transactions: List<JSONObject>, startDate: String): JSONObject; fun accountsResponse(accounts: List<JSONObject>): JSONObject }` — devolvem o JSON que o servidor Actual devolveria em `/pluggyai/transactions` e `/pluggyai/accounts` (`{"status":"ok","data":{…}}`).

Regras (de `app-pluggyai.ts`, a seguir à risca):
- `startingBalance = round(balance*100)`, negado se `type == "CREDIT"`; `balances` com `referenceDate` = data UTC de `updatedAt`.
- Cada lançamento: ignora se `date` (dia UTC) < `startDate`; em `CREDIT` inverte `amount` e `amountInAccountCurrency`; valor = `amountInAccountCurrency ?: amount`, arredondado a 2 casas; `booked = status != "PENDING"`; `date` = dia UTC da data corrigida; `payeeName` por `getPayeeName`; `notes = descriptionRaw ?: description`; `transactionId = id`; `originalDate` = dia UTC de `date`; demais campos achatados com `flattenObject` (chaves `a.b`, nulos fora, sem `amount`).
- Data corrigida: com `creditCardMetadata.installmentNumber`, `addMonthsClamped(purchaseDate ?: date, installmentNumber - 1)` (dia limitado ao último dia do mês); senão `date`.
- `getPayeeName`: `merchant.name ?: merchant.businessName`; senão, com `paymentData`, `DEBIT` → `receiver.name ?: receiver.documentNumber.value`, `CREDIT` → `payer.name ?: payer.documentNumber.value`; senão `""`.
- `all`, `booked`, `pending` ordenados por data original decrescente.
- `accountsResponse`: `{"status":"ok","data":{"accounts":[…]}}` com as contas como vieram.

- [ ] **Passo 1:** testes em `PluggyFeedTest`, cada um passando o resultado por `BankSyncFeedParsing.singleDownload` e checando `BankSyncTransaction`:
  - `bankDebitIsOutflow` (BANK, amount −50.0 → −5000);
  - `creditCardPurchaseBecomesOutflowAndBalanceNegative` (CREDIT, amount 120.0 → −12000; balance 800.0 → `balanceCents` −80000);
  - `pendingIsNotBooked`;
  - `prefersAmountInAccountCurrency`;
  - `installmentDateClampsToMonthEnd` (purchaseDate 2026-01-31, parcela 2 → 20260228; parcela 3 → 20260331);
  - `payeeFromMerchantThenPaymentData` (merchant.name; só businessName; DEBIT com receiver; CREDIT com payer só com documento; nada → "");
  - `skipsRowsBeforeStartDate`;
  - `utcDayIsUsed` (`2026-12-10T02:00:00.000Z` → 20261210);
  - `accountsResponseFeedsPluggyAccountsParser` (passa por `BankSyncFeedParsing.pluggyAccounts`).
- [ ] **Passo 2:** rodar `--tests '*PluggyFeedTest'`. Esperado: FALHA.
- [ ] **Passo 3:** implementar `PluggyFeed` em Kotlin puro (`java.time` em UTC). Cabeçalho do arquivo: "Adaptado de actualbudget/actual (MIT), packages/sync-server/src/app-pluggyai/app-pluggyai.ts".
- [ ] **Passo 4:** rodar. Esperado: PASSA.
- [ ] **Passo 5:** commit `feat(bank): conversão dos lançamentos do Pluggy`.

### Task 3: Cliente HTTP do Pluggy

**Files:**
- Create: `app/src/main/java/com/azimulkabir/actua/data/bank/pluggy/PluggyApiClient.kt`
- Test: `app/src/test/java/com/azimulkabir/actua/data/bank/pluggy/PluggyApiClientTest.kt`

**Interfaces:**
- Produces:
  - `class PluggyApiClient(clientId: String, clientSecret: String, http: OkHttpClient = OkHttpClient(), baseUrl: HttpUrl = "https://api.pluggy.ai/".toHttpUrl())`
  - `fun accounts(itemId: String): List<JSONObject>`; `fun account(accountId: String): JSONObject`; `fun transactions(accountId: String, from: String): List<JSONObject>` (todas as páginas); `fun item(itemId: String): PluggyItem`
  - `data class PluggyItem(val id: String, val status: String, val connectorName: String?)`
  - `class PluggyCredentialsRejected : Exception()` (401/403 no `/auth`); `class PluggyHttpException(val status: Int) : IOException()`.

- [ ] **Passo 0:** conferir a referência da API acima em docs.pluggy.ai (endpoints, paginação, nomes de campo). Divergência → Ruling no ledger e ajuste das Tarefas 2–3.
- [ ] **Passo 1:** testes com `MockWebServer`:
  - `authenticatesOnceAndSendsApiKey` (um `/auth`, duas chamadas com `X-API-KEY`);
  - `reauthenticatesOnceAfter401` (401 numa chamada → novo `/auth` → repete e dá certo; segundo 401 → `PluggyHttpException(401)`);
  - `rejectedCredentialsThrow` (`/auth` 401 → `PluggyCredentialsRejected`);
  - `transactionsFollowAllPages` (totalPages 2 → 2 requisições, `from` e `pageSize=500` na query, resultados somados);
  - `itemReadsStatusAndConnector`;
  - `secretNeverInUrl` (nenhuma requisição gravada tem o secret na URL).
- [ ] **Passo 2:** rodar. Esperado: FALHA.
- [ ] **Passo 3:** implementar. `apiKey` só em memória. Registrar cada chamada com `DiagnosticsLog.http(method, path sem ids, status, ms)` como `ActualServerClient.request` faz.
- [ ] **Passo 4:** rodar. Esperado: PASSA.
- [ ] **Passo 5:** commit `feat(bank): cliente da API do Pluggy`.

### Task 4: Credenciais no aparelho

**Files:**
- Create: `app/src/main/java/com/azimulkabir/actua/data/bank/pluggy/PluggyCredentialStore.kt`, `PluggyItemIds.kt` (mesmo pacote)
- Modify: `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`
- Test: `app/src/test/java/com/azimulkabir/actua/data/bank/pluggy/PluggyItemIdsTest.kt`, `app/src/test/java/com/azimulkabir/actua/data/bank/pluggy/PluggyBackupExclusionTest.kt`, `app/src/androidTest/java/com/azimulkabir/actua/data/bank/pluggy/PluggyCredentialStoreTest.kt`

**Interfaces:**
- Produces:
  - `object PluggyItemIds { fun parse(raw: String): List<String> }` (vírgula/espaço/linha, sem vazios, sem repetidos, ordem mantida);
  - `class PluggyCredentialStore(context: Context) { fun save(clientId: String, clientSecret: String, itemIds: List<String>); fun load(): PluggyCredentials?; fun clear(); val configured: Boolean }`;
  - `data class PluggyCredentials(val clientId: String, val clientSecret: String, val itemIds: List<String>)` com `toString()` que não mostra o secret.
- Secret criptografado com chave AES do Android Keystore, alias `groschen_pluggy_secret`, no padrão de `GoogleDriveTokenStore`; preferências em `groschen_pluggy`.

- [ ] **Passo 1:** testes JVM: `PluggyItemIdsTest` (`" a, b,,a\nc "` → `[a, b, c]`); `PluggyBackupExclusionTest` (`SettingsBackupPolicy.isIncluded("groschen_pluggy", k)` é falso para `client_id`, `client_secret`, `item_ids`; `PluggyCredentials(...).toString()` não contém o secret). androidTest `PluggyCredentialStoreTest`: salvar/ler/limpar; o XML de preferências não contém o secret em texto.
- [ ] **Passo 2:** rodar os JVM. Esperado: FALHA.
- [ ] **Passo 3:** implementar; adicionar `groschen_pluggy.xml` às exclusões nos dois XMLs de backup e ao conjunto de exclusões de `SettingsBackupPolicy` (junto de `actua_gdrive_auth`).
- [ ] **Passo 4:** rodar os JVM (PASSA) e compilar o androidTest.
- [ ] **Passo 5:** commit `feat(bank): credenciais do Pluggy guardadas no aparelho`.

### Task 5: Fonte do Pluggy e sincronização sem servidor

**Files:**
- Create: `app/src/main/java/com/azimulkabir/actua/data/bank/pluggy/PluggyAiSource.kt`
- Modify: `app/src/main/java/com/azimulkabir/actua/data/bank/BankSyncService.kt`
- Test: `app/src/test/java/com/azimulkabir/actua/data/bank/pluggy/DevicePluggySourceTest.kt`, `app/src/androidTest/java/com/azimulkabir/actua/data/bank/DevicePluggyBankSyncTest.kt`

**Interfaces:**
- Consumes: Tarefas 1–4.
- Produces:
  - `interface PluggyAiSource { fun accounts(): ProviderAccountsResult; fun download(accountId: String, startDate: String): BankSyncDownload }`
  - `class DevicePluggySource(client: PluggyApiClient, itemIds: List<String>) : PluggyAiSource` — `accounts()` junta as contas de todos os itens (item com erro vira `ProviderAccountsResult.Error` com o nome do banco); `download` = `account` + `transactions` → `PluggyFeed.transactionsResponse` → `BankSyncFeedParsing.singleDownload`. Antes de baixar, `item(account.itemId)`: status `LOGIN_ERROR`, `OUTDATED` ou `WAITING_USER_INPUT` → `BankSyncDownload(accountId, emptyList(), "failed", "Renove a conexão com <banco> no Meu Pluggy")` (texto vindo de string resource, passado no construtor).
  - `class ServerPluggySource(server, serverUrl, token, fileId) : PluggyAiSource` — as chamadas atuais.
  - `BankSyncService(..., server: ActualServerClient?, ..., pluggy: PluggyAiSource? = null)` e `sync(serverUrl: String?, token: String?, …)`. Ramo `"pluggyai"` usa `pluggy` se não nulo; senão o servidor. Conta de outro provedor sem servidor → `BankSyncFailure(noServerMessage, status = null)`.
  - Falha de rede (`IOException`) no Pluggy → `BankSyncFailure(problem, status = null)` (não grava status). `PluggyCredentialsRejected` → `status = "failed"`, mensagem "Client ID ou Secret do Pluggy recusado".

- [ ] **Passo 1:** JVM `DevicePluggySourceTest` com MockWebServer: `downloadConvertsThroughFeed`; `consentExpiredReportsRenewWithBankName`; `accountsMergeAllItems`; `oneBrokenItemDoesNotHideOthers` (decidir: `Available` com as contas boas e o problema reportado — registrar Ruling). androidTest `DevicePluggyBankSyncTest`: orçamento local (`createBudget`), conta vinculada `pluggyai` + conta `simpleFin`; `BankSyncService(server = null, pluggy = fake)` importa as linhas do Pluggy e reporta a do SimpleFIN com a mensagem de "sem servidor".
- [ ] **Passo 2:** rodar o JVM. Esperado: FALHA.
- [ ] **Passo 3:** implementar.
- [ ] **Passo 4:** rodar JVM (PASSA), compilar androidTest, rodar a suíte JVM inteira (a mudança de assinatura toca `BankSyncService`).
- [ ] **Passo 5:** commit `feat(bank): sincronização do Pluggy direto do aparelho`.

### Task 6: Repositório e telas

**Files:**
- Modify: `app/src/main/java/com/azimulkabir/actua/data/ActuaRepository.kt`, `app/src/main/java/com/azimulkabir/actua/ui/banksync/BankSyncScreen.kt`, `app/src/main/java/com/azimulkabir/actua/ui/navigation/BankSyncNavigationActions.kt`, `app/src/main/java/com/azimulkabir/actua/ui/navigation/AppNavigation.kt`, strings (9 idiomas)
- Test: `app/src/test/java/com/azimulkabir/actua/data/bank/pluggy/PluggyRoutingTest.kt`, `app/src/androidTest/java/com/azimulkabir/actua/ui/banksync/BankSyncPluggyDeviceTest.kt`

**Interfaces:**
- Produces: `internal object PluggyRouting { fun useDevice(deviceConfigured: Boolean, serverConnected: Boolean): Boolean = deviceConfigured || !serverConnected }`; `ActuaRepository.removeDevicePluggyCredentials()`; `ActuaRepository.pluggyStoredOnDevice: Boolean`.

Comportamento:
- `setPluggyAiCredentials`: sem servidor conectado (ou com credenciais já no aparelho) → `PluggyCredentialStore.save` + agenda a tarefa diária (Tarefa 7); com servidor e sem credenciais no aparelho → como hoje.
- `bankSyncProviderConfigured("pluggyai")`, `discoverPluggyAiAccounts()` e `syncBanks()` montam `DevicePluggySource` quando `PluggyRouting.useDevice(...)`. `syncBanks` funciona sem servidor (`bankSyncClient()` deixa de ser obrigatório: `server`, `serverUrl`, `token` nulos).
- Os outros provedores sem servidor seguem mostrando "Conecte ao servidor Actual" na tela.
- `BankSyncScreen`, seção Pluggy: com credenciais no aparelho ou sem servidor, esconder o interruptor "só este orçamento", mostrar a nota "Guardado só neste aparelho. Crie as conexões no Meu Pluggy e cole os Item IDs." com link para `https://docs.pluggy.ai/pt/docs/guides/meu-pluggy-personal-use`, e um botão "Remover do aparelho".
- `AppNavigation`: `syncBanksOnOpen()` também quando `SyncRunResult.NotConfigured` (orçamento local).

- [ ] **Passo 1:** JVM `PluggyRoutingTest` (as 4 combinações). androidTest `BankSyncPluggyDeviceTest`: sem servidor, a seção Pluggy não mostra "só este orçamento" e mostra a nota e "Remover do aparelho".
- [ ] **Passo 2:** rodar o JVM. Esperado: FALHA.
- [ ] **Passo 3:** implementar; strings nos 9 idiomas.
- [ ] **Passo 4:** validação completa (comando das restrições globais). Esperado: PASSA, lint 0 erros.
- [ ] **Passo 5:** commit `feat(bank): Pluggy sem servidor nas telas de sincronização`.

### Task 7: Sincronização diária em segundo plano

**Files:**
- Create: `app/src/main/java/com/azimulkabir/actua/data/bank/pluggy/PluggyDailySync.kt`
- Modify: `ActuaRepository.kt` (agendar/cancelar ao salvar/remover credenciais), `AndroidManifest.xml` só se o WorkManager exigir
- Test: `app/src/androidTest/java/com/azimulkabir/actua/data/bank/pluggy/PluggyDailySyncTest.kt`, `app/src/test/java/com/azimulkabir/actua/data/bank/pluggy/PluggyDailyDecisionTest.kt`

**Interfaces:**
- Produces: `object PluggyDailySync { const val WORK_NAME = "groschen-pluggy-daily"; fun schedule(context: Context); fun cancel(context: Context); fun shouldRun(credentialsPresent: Boolean, linkedPluggyAccounts: Int, activeBudget: Boolean): Boolean }`; `class PluggyDailySyncWorker : CoroutineWorker` — abre `ActuaRepository(context)` como `CapturedImportWorker` faz, chama `syncBanks(onlyAccountIds = contas pluggyai)` e fecha; sem notificação, exceto quando entram lançamentos novos (reusa `NewBankTransactions`).
- Periódico de 24 h, `NetworkType.CONNECTED`, `ExistingPeriodicWorkPolicy.KEEP`.

- [ ] **Passo 1:** JVM `PluggyDailyDecisionTest` (`shouldRun` só com credenciais, ≥1 conta vinculada e orçamento ativo). androidTest com `work-testing`: `schedule` cria trabalho único com rede conectada e intervalo de 24 h; `cancel` remove.
- [ ] **Passo 2:** rodar o JVM. Esperado: FALHA.
- [ ] **Passo 3:** implementar.
- [ ] **Passo 4:** rodar o JVM (PASSA) e compilar o androidTest.
- [ ] **Passo 5:** commit `feat(bank): sincronização diária do Pluggy`.

### Task 8: Documentação, créditos e verificação final

**Files:**
- Modify: `NOTICE.md`, `CHANGELOG.md`, `docs/FEATURES.md`, `BACKEND_PARITY.md` (Pluggy sem servidor é exclusivo do Groschen), `README.md` (seção "Conectar seu banco (Pluggy, grátis)" com o passo a passo do Meu Pluggy), `docs/superpowers/HANDOFF.md`

- [ ] **Passo 1:** escrever a documentação. O passo a passo do README: criar conta em dashboard.pluggy.ai, criar aplicação, copiar Client ID e Secret, conectar cada banco pelo conector Meu Pluggy, copiar o Item ID, colar tudo em Contas → Adicionar conta → Configurar sincronização bancária → Pluggy.
- [ ] **Passo 2:** `NOTICE.md`: crédito à tradução de `app-pluggyai.ts` do Actual (MIT, Copyright James Long), com o texto da licença MIT.
- [ ] **Passo 3:** validação completa. Esperado: PASSA, lint 0 erros.
- [ ] **Passo 4:** gerar o APK de depuração (`assembleDebug`), conferir assinatura com `apksigner verify`, entregar ao usuário.
- [ ] **Passo 5:** HANDOFF (o que passou, o que precisa de aparelho: androidTests e o primeiro teste real com o Meu Pluggy), commit `docs: Pluggy sem servidor`, push de `pluggy-direto`.
