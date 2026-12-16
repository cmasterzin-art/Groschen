# Groschen — Parte 1: Base do app — Plano de implementação

> **Para agentes:** SUB-SKILL OBRIGATÓRIA: use superpowers:subagent-driven-development ou superpowers:executing-plans para executar este plano tarefa por tarefa. Os passos usam caixas (`- [ ]`) para acompanhamento.

**Objetivo:** transformar o fork do Actua no app "Groschen": identidade própria, sem cobrança nem Play Store, orçamento novo no modo de acompanhamento e tela inicial no estilo Organizze.

**Arquitetura:** o histórico do Actua já está junto na branch `parte-1-base` (merge `e37ad5c3`). O pacote Kotlin e o `namespace` continuam `com.azimulkabir.actua`; mudam o `applicationId`, os textos e os esquemas. A tela inicial ganha cinco seções novas em `HomeSection`, calculadas por uma função pura (`GroschenHomeFigures`) e escolhidas pelo `HomeLayoutPlanner` conforme o tipo de orçamento.

**Tecnologia:** Kotlin 2.5, Jetpack Compose/Material 3, AGP 9.5, JUnit 4 (JVM) e AndroidJUnit4 (aparelho/emulador), daemon Gradle no JDK 25.

**Design:** `docs/superpowers/specs/2026-12-16-groschen-base-design.md`. Quem executa lê o design e este plano. Regras de dados e sincronização: `AGENTS.md` (as do Actua continuam valendo).

## Restrições globais

- `applicationId = "io.github.cmasterzinart.groschen"`; debug com sufixo `.debug`, rótulo "Groschen Debug"; `instrumented` com sufixo `.test`; benchmark `io.github.cmasterzinart.groschen.benchmark`.
- `namespace` e pacote Kotlin continuam `com.azimulkabir.actua`. Não renomear diretórios de código.
- `versionName = "0.1.0"`, `versionCode = 1`.
- Esquema de deep link `groschen://` substitui `actua://`. O esquema `actualbudget://` fica (compatibilidade com o Actual). O redirecionamento OAuth passa a ser `io.github.cmasterzinart.groschen:/oauth2redirect`.
- Nenhum código, texto, ícone ou visual do Organizze. Ele só define que funções existem.
- Formato do Actual intacto: centavos `Long`, datas `YYYYMMDD`, CRDT, Merkle, protobuf. Escritas sincronizadas só pelos writers e por `applyLocalMessages`.
- Orçamentos existentes ou importados nunca mudam de tipo.
- `LICENSE` e `NOTICE.md` ficam; `NOTICE.md` ganha o crédito do Groschen como fork modificado do Actua (Azimul Kabir), do Actuali (Matt Farrell) e do Actual (James Long).
- Nenhum teste é apagado ou enfraquecido para o build passar. Testes de código **removido** (cobrança, avaliação na Play) saem junto com o código.
- Textos novos: `values/` (en) e `values-pt-rBR/`. Outros idiomas caem no inglês.
- Comando de validação, depois da Tarefa 2 (sem flavor): `./gradlew assembleDebug testInstrumentedUnitTest lintDebug`.

## Foco da revisão

Situações que o design implica, que nenhum teste cobriria sozinho, e onde ficou o teste:

1. **Lançamento sem categoria** (comum em importações por notificação) no modo de acompanhamento: deve contar como receita ou despesa pelo sinal, não sumir. Teste na Tarefa 6 (`uncategorizedCountsBySign`).
2. **Transferência entre conta e cartão, ou para conta fora do orçamento**: não é receita nem despesa, mesmo que a calculadora atual do Actua conte a ida para fora do orçamento. Teste na Tarefa 6 (`transfersNeverCount`).
3. **Usuário que já salvou um layout** e depois muda o orçamento de envelopes para acompanhamento: o layout dele fica, só o "Pronto para orçar" sai. Teste na Tarefa 7 (`trackingKeepsSavedLayoutButHidesReadyToBudget`).
4. **Categoria com limite zero e gasto positivo**: a barra e a ordenação não podem dividir por zero; vai para o topo como 100 %+ estourado. Teste na Tarefa 6 (`zeroLimitWithSpendingSortsFirst`).
5. **Drive sem client ID personalizado**: o botão do Drive mostra a explicação e não abre um login que falharia. Teste na Tarefa 3 (`noDefaultClientId`).

---

### Tarefa 1: Ferramentas e linha de base

**Arquivos:** nenhum no código. Resultado registrado em `docs/superpowers/HANDOFF.md`.

- [ ] **Passo 1: Instalar JDK 25 e Android SDK 37 neste ambiente.** O daemon pede JDK 25 (`gradle/gradle-daemon-jvm.properties`). Tentar pelo apt (`*.ubuntu.com` é permitido) e pelo SDK Manager. `dl.google.com` não está na lista de hosts da rede; se o SDK não baixar, registrar o host bloqueado e usar o CI (Passo 3).
- [ ] **Passo 2: Rodar a linha de base no merge, antes de qualquer mudança.**
  Rodar: `./gradlew assembleDebug testPlaystoreInstrumentedUnitTest lintPlaystoreDebug`
  Esperado: tudo passa. Qualquer falha preexistente vai para o HANDOFF com o nome do teste: ela não conta contra as tarefas seguintes.
- [ ] **Passo 3 (só se o Passo 1 falhar):** fazer push de `parte-1-base` e usar o `android-ci.yml` como linha de base. Conferir com `gh run list --branch parte-1-base`.
- [ ] **Passo 4: Commit** do HANDOFF atualizado: `docs: registra ferramentas e linha de base da Parte 1`.

### Tarefa 2: Identidade do Groschen e fim do flavor `playstore`

**Arquivos:**
- Modificar: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/debug/res/values/strings.xml` (ou onde estiver "Actua Debug"), `app/src/main/res/values*/strings*.xml` (`app_name` e textos visíveis com "Actua"), `macrobenchmark/` e `baselineprofile/` (applicationId alvo).
- Mover: `app/src/playstore/AndroidManifest.xml` (aliases do ícone e o provider de recibos, **sem** a permissão `com.android.vending.BILLING`) para `app/src/main/AndroidManifest.xml`; `app/src/playstore/java/.../data/receipts/ReceiptScannerFactory.kt` e `app/src/playstore/res/xml/receipt_paths.xml` para `app/src/main/`.
- Teste: `app/src/test/java/com/azimulkabir/actua/BuildIdentityTest.kt`

**Interfaces:**
- Produz: variantes `debug`, `instrumented` e `release` sem flavor; tarefas `testInstrumentedUnitTest`, `lintDebug`, `connectedInstrumentedAndroidTest`.

- [ ] **Passo 1: Teste que falha**

```kotlin
class BuildIdentityTest {
    @Test fun applicationIdIsGroschen() =
        assertTrue(BuildConfig.APPLICATION_ID.startsWith("io.github.cmasterzinart.groschen"))
    @Test fun versionRestarts() { assertEquals("0.1.0", BuildConfig.VERSION_NAME); assertEquals(1, BuildConfig.VERSION_CODE) }
}
```

- [ ] **Passo 2:** rodar `./gradlew testPlaystoreInstrumentedUnitTest --tests '*BuildIdentityTest'`. Esperado: FALHA (id do Actua).
- [ ] **Passo 3: Implementar.** `applicationId`, versão, remover `flavorDimensions`/`productFlavors`, trocar as dependências `playstoreImplementation` por `implementation` (ML Kit fica) e apagar `billing` e `play-review` dali e do `libs.versions.toml`. Renomear as variáveis de assinatura `ACTUA_KEY_*` para `GROSCHEN_KEY_*`. `actua://` vira `groschen://` no manifesto e em quem monta esses links (procurar `"actua://"` no Kotlin e nos atalhos). `app_name` = "Groschen" e "Groschen Debug". O `<data android:scheme="com.azimulkabir.actua" />` do redirecionamento OAuth vira `io.github.cmasterzinart.groschen`.
  A tarefa que copia changelogs do `fastlane/` para os assets sai daqui (a nota "What's new" que a usa sai na Tarefa 4; até lá, a ausência do asset precisa resultar em "sem nota", conferir).
- [ ] **Passo 4:** rodar `./gradlew assembleDebug testInstrumentedUnitTest lintDebug`. Esperado: PASSA, com os mesmos testes da linha de base (menos nenhum).
- [ ] **Passo 5: Commit** `build: identidade Groschen e variante única`.

### Tarefa 3: Google Drive sem client padrão

**Arquivos:**
- Modificar: `app/src/main/java/com/azimulkabir/actua/data/budget/gdrive/GoogleDriveConfig.kt`, `GoogleDriveAuthManager.kt`, `GoogleDrivePreferences.kt`, `ui/settings/BackupsScreen.kt`, strings de backup (en, pt-BR).
- Teste: `app/src/test/java/com/azimulkabir/actua/data/budget/gdrive/GoogleDriveConfigTest.kt` (criar ou estender)

**Interfaces:**
- Produz: `GoogleDriveConfig.REDIRECT_URI = "io.github.cmasterzinart.groschen:/oauth2redirect"`, `DEFAULT_ROOT_FOLDER_NAME = "Groschen Backups"`, `fun GoogleDrivePreferences.effectiveClientId(): String?` (null sem client personalizado).

- [ ] **Passo 1: Testes que falham**: `noDefaultClientId` (a classe não tem `DEFAULT_CLIENT_ID`; `effectiveClientId()` com campo vazio ou só espaços dá `null`), `customClientIdIsTrimmed`, `redirectUsesGroschenScheme`.
- [ ] **Passo 2:** rodar `--tests '*GoogleDriveConfigTest'`. Esperado: FALHA.
- [ ] **Passo 3: Implementar.** Remover `DEFAULT_CLIENT_ID`. Onde ele era usado, `effectiveClientId()`; se `null`, o cartão do Drive em Backups fica desativado com o texto `backup_gdrive_needs_client_id` ("Para usar o Google Drive, informe o seu client ID OAuth em Client ID personalizado."). Backups locais e WebDAV não mudam.
- [ ] **Passo 4:** rodar a validação completa. Esperado: PASSA.
- [ ] **Passo 5: Commit** `feat(backup): Drive só com client ID próprio`.

### Tarefa 4: Fora cobrança, avaliação e Play Store

**Arquivos:**
- Apagar: `app/src/main/java/.../billing/` (inteiro), `app/src/playstore/` (o que restou), `ui/settings/SupportPrompt.kt`, `ui/settings/RatingPrompt.kt`, a nota "What's new"; testes `billing/SupportPurchaseStateTest.kt`, `ui/settings/RatingPromptTest.kt`.
- Modificar: `data/preferences/SupporterPerks.kt`, `ui/settings/SettingsScreen.kt`, `ui/navigation/AppNavigation.kt`, `ui/navigation/GreetingState.kt`, `MainActivity.kt`, `DisconnectResetActivity.kt`, `ui/celebrations/*`, `ui/components/CategoryIconPicker.kt`, `ui/settings/AppIconSettings.kt`, `AccentSettings.kt`, `WidgetStyleSettings.kt`, `widget/*`, `ui/home/CustomizeHomeScreen.kt`, e os testes de cada um que citam apoiador.
- Criar: `ui/settings/AboutScreen.kt` (créditos e licença).
- Apagar do repositório: `fastlane/`, `.github/workflows/discord-notifications.yml`, `play-store-listing.yml`, `play-store-listing-text.yml`, `android-release.yml`, `.github/actions/update-play-listing-text/`.

**Interfaces:**
- Produz: `object SupporterPerks { const val unlocked: Boolean = true }`. Todo lugar que lia `SupporterPerks(context).isSupporter` ou `supporterPerksAvailable()` passa a tratar os extras como liberados; o parâmetro `isSupporter` dos composables sai quando só existia para bloquear.

- [ ] **Passo 1: Ajustar os testes primeiro.** Em `SupporterPerksTest`, `AppIconsTest`, `CategoryIconTest`, `CelebrationPolicyTest`, `WidgetLookTest`, `WidgetStyleTest`: os casos "não apoiador fica bloqueado" passam a afirmar que **tudo está liberado** (ex.: `AppIcon.entries.none { it.lockedFor() }`). Casos que não falam de apoiador ficam como estão.
- [ ] **Passo 2:** rodar os testes acima. Esperado: FALHA (ainda há bloqueio).
- [ ] **Passo 3: Implementar.** Remover bloqueios, o canal de compra e a página "Apoie"; o item de Ajustes vira "Sobre" → `AboutScreen` com nome, versão, GPL-3.0, link do repositório Groschen e os créditos de `NOTICE.md`. O `pr-risk.yml` e os workflows de paridade ficam só se rodarem sem segredos; os que exigem checkout externo ficam desativados com `if: false` e um comentário dizendo o motivo.
- [ ] **Passo 4:** rodar a validação e `git grep -nE "billing|BillingClient|play\.review|vending|SupportBilling|launchAppReview" -- app`. Esperado: build/testes PASSAM; o grep não acha nada.
- [ ] **Passo 5: Commit** `refactor: remove cobrança, avaliação e fluxos da Play Store`.

### Tarefa 5: Documentos do projeto

**Arquivos:** `README.md`, `AGENTS.md`, `CLAUDE.md`, `NOTICE.md`, `PRIVACY.md`, `TERMS.md`, `CONTRIBUTING.md`, `RELEASE_SMOKE_TEST.md`, `.github/ISSUE_TEMPLATE/*`, `.github/PULL_REQUEST_TEMPLATE.md`, `.github/CODEOWNERS`, `.github/MAINTAINER_NOTES.md`.

- [ ] **Passo 1:** reescrever `README.md` (app pessoal, fork do Actua, como compilar), `AGENTS.md` e `CLAUDE.md` (sem fluxo de issue/PR obrigatório, sem Play Store; o mapa do repositório e as seções "Data and sync invariants" e "Kotlin and Compose conventions" ficam **na íntegra**; comandos de build sem flavor). `NOTICE.md` ganha o parágrafo do Groschen e mantém os créditos atuais. `PRIVACY.md`, `TERMS.md`, `CONTRIBUTING.md`, modelos de issue/PR, `CODEOWNERS` e `MAINTAINER_NOTES.md` saem.
- [ ] **Passo 2:** verificar links: `git grep -n "\](" -- '*.md' | grep -v http` aponta só para arquivos que existem.
- [ ] **Passo 3: Commit** `docs: documentos do Groschen`.

### Tarefa 6: Números da tela inicial (lógica pura)

**Arquivos:**
- Criar: `app/src/main/java/com/azimulkabir/actua/ui/home/GroschenHomeFigures.kt`
- Teste: `app/src/test/java/com/azimulkabir/actua/ui/home/GroschenHomeFiguresTest.kt`

**Interfaces:**
- Consome: `Account`, `Transaction` (`type`, `amountCents`, `categoryIsIncome`, `splits`, `date`), `CreditCardStatus` (`accountId`, `accountName`, `balanceCents`, `config`, `statementDues`, `closed`), `BudgetGroup`/`BudgetCategory` (limite e gasto do mês, como o Budget tab já calcula).
- Produz:

```kotlin
data class CardSummary(val accountId: String, val name: String, val openStatementCents: Long, val dueDate: DayDate?)
data class LimitUsage(val categoryId: String, val name: String, val spentCents: Long, val limitCents: Long) {
    val fraction: Float  // spent/limit; limit 0 e gasto > 0 → Float.POSITIVE_INFINITY; ambos 0 → 0f
}
data class GroschenHomeFigures(
    val overallBalanceCents: Long,
    val accounts: List<Account>,
    val monthIncomeCents: Long,
    val monthExpenseCents: Long,
    val cards: List<CardSummary>,
    val limits: List<LimitUsage>,
) { companion object {
    fun from(accounts: List<Account>, monthTransactions: List<Transaction>,
             cards: List<CreditCardStatus>, groups: List<BudgetGroup>, today: LocalDate): GroschenHomeFigures
} }
```

- [ ] **Passo 1: Testes que falham** (contas e valores sintéticos, em centavos):
  - `overallBalanceSumsOpenNonCardAccounts`: corrente 100_000, poupança fora do orçamento 50_000, fechada 999, cartão −30_000 → `150_000`.
  - `accountsExcludeCardsAndClosed`: `accounts.map { it.id } == listOf("corrente", "poupanca")`.
  - `transfersNeverCount`: transferência corrente→poupança fora do orçamento (−20_000) e pagamento de fatura corrente→cartão → receita 0, despesa 0.
  - `cardPurchaseCountsOnPurchaseDate`: compra de −5_000 no cartão em 20261210 com categoria de despesa → despesa 5_000 em dezembro.
  - `uncategorizedCountsBySign`: +3_000 sem categoria → receita 3_000; −1_000 sem categoria → despesa 1_000.
  - `splitsUseEachLine`: um lançamento dividido em linha de receita e de despesa soma cada linha no lado certo.
  - `cardsShowOpenStatementAndDue`: o primeiro `StatementDue` não pago dá `openStatementCents` e `dueDate`; sem `statementDues`, usa `-balanceCents` e o vencimento do ciclo atual por `CreditCardCycle`.
  - `limitsOnlyCategoriesWithLimitSortedByUsage`: categorias de despesa com limite > 0 (ou limite 0 e gasto > 0), ordenadas por `fraction` decrescente; categorias de receita e ocultas ficam fora.
  - `zeroLimitWithSpendingSortsFirst`.
- [ ] **Passo 2:** rodar `./gradlew testInstrumentedUnitTest --tests '*GroschenHomeFiguresTest'`. Esperado: FALHA (classe não existe).
- [ ] **Passo 3: Implementar** `GroschenHomeFigures.from`. Um cartão é conta cujo id está em `cards`. A soma de receita e despesa é própria; **não** reutilizar `AccountMonthlySummaryCalculator`, que conta transferência para fora do orçamento.
- [ ] **Passo 4:** rodar o teste. Esperado: PASSA.
- [ ] **Passo 5: Commit** `feat(home): números da tela inicial do Groschen`.

### Tarefa 7: Layout padrão por tipo de orçamento

**Arquivos:**
- Modificar: `app/src/main/java/com/azimulkabir/actua/data/home/HomeLayout.kt`, `data/preferences/HomePreferences.kt`, strings `home_*` (en, pt-BR).
- Teste: `app/src/test/java/com/azimulkabir/actua/data/home/HomeLayoutTest.kt`

**Interfaces:**
- Produz:
  - Novas entradas de `HomeSection`, nesta ordem, **depois** das atuais (para não mudar a ordem padrão do Actua): `OVERALL_BALANCE`, `MONTH_INCOME_EXPENSES`, `ACCOUNTS`, `CARDS`, `SPENDING_LIMITS`. Títulos pt-BR: "Saldo geral", "Receitas e despesas do mês", "Contas", "Cartões", "Limites de gastos".
  - `HomeLayout.default(tracking: Boolean): HomeLayout`. Envelopes: a ordem atual do Actua com as cinco novas no fim e **ocultas**. Acompanhamento: as cinco novas primeiro, nesta ordem, depois as demais, todas ocultas; `READY_TO_BUDGET` oculto.
  - `HomeLayoutPlanner.sanitize(layout, tracking: Boolean)`, `offered(tracking: Boolean)`, e o mesmo parâmetro em `restrict`, `restore`, `moveSection*` e `setHidden`. Em envelopes, `READY_TO_BUDGET` continua fixo no topo e sempre visível. Em acompanhamento, não é fixo, está fora de `offered` e fica sempre em `hidden`.
  - `offered` perde o parâmetro `supporter` (a saudação passa a ser oferecida a todos, Tarefa 4).
  - `HomeLayoutCodec.decode(raw: String?, tracking: Boolean)`; `HomePreferences.layout(tracking: Boolean)` e `restoreDefaults(tracking: Boolean)`.
- [ ] **Passo 1: Testes que falham**, ao lado dos existentes (que passam a chamar com `tracking = false` e continuam afirmando o mesmo):
  - `trackingDefaultShowsFiveBlocksInOrder`: `default(true).visibleSections == listOf(OVERALL_BALANCE, MONTH_INCOME_EXPENSES, ACCOUNTS, CARDS, SPENDING_LIMITS)`.
  - `envelopeDefaultUnchanged`: `default(false).visibleSections` igual à lista anterior do Actua (todas as entradas antigas).
  - `trackingKeepsSavedLayoutButHidesReadyToBudget`: um layout salvo de envelopes decodificado com `tracking = true` mantém a ordem e os ocultos do usuário e só acrescenta `READY_TO_BUDGET` aos ocultos.
  - `trackingCannotUnhideReadyToBudget`: `setHidden(layout, READY_TO_BUDGET, false, tracking = true)` devolve o layout sem mudança.
  - `envelopePinsReadyToBudget`: continua valendo o teste atual de fixação.
- [ ] **Passo 2:** rodar `--tests '*HomeLayoutTest'`. Esperado: FALHA.
- [ ] **Passo 3: Implementar.** `decode(null, tracking)` devolve `default(tracking)`; um layout salvo nunca é trocado pelo padrão.
- [ ] **Passo 4:** rodar `--tests '*HomeLayout*'`. Esperado: PASSA.
- [ ] **Passo 5: Commit** `feat(home): layout padrão do Groschen no modo de acompanhamento`.

### Tarefa 8: Seções da tela inicial na interface

**Arquivos:**
- Criar: `app/src/main/java/com/azimulkabir/actua/ui/home/GroschenHomeSections.kt`
- Modificar: `ui/home/HomeScreen.kt` (o `when (section)`), `ui/home/HomeDashboardProjection.kt` (novo campo `groschen: GroschenHomeFigures?`), `ui/navigation/AppNavigation.kt` (passa `tracking` ao layout e as statuses de cartão à projeção), `ui/home/CustomizeHomeScreen.kt`.
- Teste: `app/src/androidTest/java/com/azimulkabir/actua/ui/home/GroschenHomeSectionsTest.kt`; ajustar `CustomizeHomeScreenTest.kt`.

**Interfaces:**
- Consome: `GroschenHomeFigures` (Tarefa 6), `HomeLayout.default(tracking)` e `HomePreferences.layout(tracking)` (Tarefa 7).
- Produz: `@Composable fun OverallBalanceSection(cents: Long, hideDecimals: Boolean, onClick: () -> Unit)`, `MonthIncomeExpensesSection(incomeCents: Long, expenseCents: Long, hideDecimals: Boolean, onClick: () -> Unit)`, `AccountsSection(accounts: List<Account>, …, onAccountClick: (String) -> Unit)`, `CardsSection(cards: List<CardSummary>, …, onCardClick: (String) -> Unit)`, `SpendingLimitsSection(limits: List<LimitUsage>, …, onCategoryClick: (String) -> Unit)`. Cada um com `testTag` igual ao nome de `HomeSection` em minúsculas (`"home_overall_balance"` etc.).

- [ ] **Passo 1: Teste de interface que falha:** `HomeScreen` com uma projeção sintética e `sections = HomeLayout.default(true).visibleSections` mostra as cinco `testTag`, nessa ordem vertical; `SpendingLimitsSection` com uma categoria estourada mostra a barra cheia e o valor excedido.
- [ ] **Passo 2:** rodar `./gradlew connectedInstrumentedAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.azimulkabir.actua.ui.home.GroschenHomeSectionsTest`. Esperado: FALHA. Sem emulador, registrar e seguir; o teste roda na Tarefa 10.
- [ ] **Passo 3: Implementar** reaproveitando `DashboardSectionHeader`, `CollapsibleBody`, `MonthMetric`/`MonthBar`, os itens de conta das favoritas e `formatMoneyCents`. A seção de limites usa `LinearProgressIndicator` com `fraction.coerceIn(0f, 1f)` e cor de erro acima de 1. Telas que rolam sob a barra flutuante seguem a regra de `floatingBarClearance()` do `AGENTS.md`. O botão de novo lançamento flutuante já existe: conferir que aparece na tela inicial nos dois tipos de orçamento.
- [ ] **Passo 4:** validação JVM completa + o teste do Passo 2 (se houver emulador). Esperado: PASSA.
- [ ] **Passo 5: Commit** `feat(home): blocos de saldo, mês, contas, cartões e limites`.

### Tarefa 9: Orçamento novo em modo de acompanhamento, com textos de limite

**Arquivos:**
- Modificar: `app/src/main/java/com/azimulkabir/actua/data/budget/BlankBudgetFactory.kt`, `data/budget/BudgetFileManager.kt`, `ui/budget/BudgetScreen.kt` (rótulos e barra por categoria), `res/values/strings_budget_home.xml`, `res/values-pt-rBR/strings_budget_home.xml`.
- Teste: `app/src/androidTest/java/com/azimulkabir/actua/data/budget/BudgetFileManagerLiveFilesTest.kt` (estender), `app/src/test/java/com/azimulkabir/actua/ui/budget/BudgetLabelsTest.kt`.

**Interfaces:**
- Produz: `BlankBudgetFactory.create(destination: File, budgetType: String = ActualBudgetDatabase.BUDGET_TYPE_TRACKING)`; `BudgetFileManager.createBudget(name: String)` sem mudança de assinatura. Strings `budget_limit` ("Limit"/"Limite"), `budget_remaining` ("Remaining"/"Restante"), `budget_limit_amount` ("Limit %1$s"/"Limite %1$s"). `internal fun budgetColumnLabels(tracking: Boolean): BudgetColumnLabels` com os `@StringRes` de orçado e saldo.

> **Desvio do design, deliberado:** o design diz gravar `budgetType` "pelo caminho de preferências sincronizadas". Um orçamento recém-criado ainda não está aberto no repositório nos três pontos de criação (`NoBudgetScreen`, os dois do `ConnectionScreen`). O plano grava a linha `preferences(id='budgetType', value='tracking')` no próprio arquivo em branco, como o `seedDashboard` já faz com o painel: é linha de base sem mensagem CRDT, igual ao que o Actual faz ao criar orçamentos, e vai ao servidor dentro do arquivo enviado por `uploadArchive`. Orçamentos baixados, importados ou restaurados não passam por `BlankBudgetFactory` e não mudam.

- [ ] **Passo 1: Testes que falham**
  - androidTest `newLocalBudgetIsTracking`: `createBudget("Casa")`, abrir com `ActualBudgetDatabase` e afirmar `fetchBudgetType() == BUDGET_TYPE_TRACKING`.
  - androidTest `restoredBudgetKeepsItsType`: restaurar um arquivo de envelopes do fixture existente e afirmar `BUDGET_TYPE_ENVELOPE`.
  - JVM `trackingUsesLimitLabels` / `envelopeKeepsBudgetedLabels` sobre `budgetColumnLabels`.
- [ ] **Passo 2:** rodar os testes JVM (FALHA) e, com emulador, os androidTest (FALHA).
- [ ] **Passo 3: Implementar.** Em `BudgetScreen`, onde já existe `trackingBudget = overview.toBudgetCents == null`, usar `budgetColumnLabels(trackingBudget)` e, no modo de acompanhamento, uma barra por categoria com `LimitUsage.fraction` da Tarefa 6 (gasto ÷ limite). Envelopes ficam visualmente iguais.
- [ ] **Passo 4:** validação completa. Esperado: PASSA.
- [ ] **Passo 5: Commit** `feat(budget): orçamento novo em acompanhamento, com limites`.

### Tarefa 10: Verificação final

- [ ] **Passo 1:** `./gradlew assembleDebug testInstrumentedUnitTest lintDebug`. Esperado: PASSA; lint sem erro novo em relação à linha de base da Tarefa 1.
- [ ] **Passo 2:** `git grep -niE "\bactua\b" -- app/src/main/res app/src/main/AndroidManifest.xml app/src/main/shortcuts` não acha texto visível nem identificador externo com "Actua", exceto créditos e o nome de pacote interno. Conferir também nomes de arquivos exportados (procurar `"actua-` e `Actua-` no Kotlin).
- [ ] **Passo 3 (com emulador):** `connectedInstrumentedAndroidTest` completo; instalar o APK de debug ao lado de um APK do Actua e conferir que os dois abrem; capturas de tela da tela inicial (orçamento novo), da tela de orçamento e de Ajustes → Sobre, salvas em `docs/superpowers/captures/parte-1/`. Sem emulador neste ambiente: dizer isso no HANDOFF e deixar o passo listado como pendente.
- [ ] **Passo 4:** atualizar `docs/superpowers/HANDOFF.md` (o que passou, o que ficou pendente) e fazer push de `parte-1-base`.
