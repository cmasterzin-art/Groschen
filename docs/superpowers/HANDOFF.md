# Passagem de trabalho (2026-12-16)

Estado do Groschen ao fim da Parte 1 (branch `parte-1-base`), na nuvem.

## Decidido

- Groschen é um fork pessoal do **Actua** (https://github.com/azimul-kabir/actua, GPL-3.0),
  completado com as funções do Organizze. O Organizze é apenas **referência de funções**:
  nenhum código, recurso gráfico, texto ou visual dele entra no projeto.
- Modelo de orçamento padrão: acompanhamento (estilo Organizze); envelopes como opção avançada.
- Ordem: Parte 1 (base), depois 2 (cartão: parcelas e fatura), 3 (pendentes e previsão),
  4 (equilíbrio financeiro), 5 (investimentos).
- O design da Parte 1 está em
  `docs/superpowers/specs/2026-12-16-groschen-base-design.md`, aprovado para planejamento.

## Parte 1 — feito

Plano: `docs/superpowers/plans/2026-12-16-groschen-base.md`, executado tarefa por tarefa na branch
`parte-1-base` (mesclada em `main` em 2026-12-16, junto com `pluggy-direto`).

- Identidade: `applicationId` `io.github.cmasterzinart.groschen`, nome Groschen, versão 0.1.0 (1),
  esquema `groschen://`, redirecionamento OAuth próprio; o Drive só funciona com client ID próprio.
- Sem cobrança, avaliação na Play, fastlane nem fluxos de publicação. Créditos em `NOTICE.md` e em Ajustes.
- Documentação: README em português, AGENTS.md e CLAUDE.md do Groschen.
- Tela inicial: blocos Saldo geral, Receitas e despesas do mês, Contas, Cartões e Limites de gastos
  (`GroschenHomeFigures`), que abrem o layout padrão de um orçamento de acompanhamento.
- Orçamento novo criado no app começa em acompanhamento; a tela de orçamento mostra Limite / Restante
  e uma barra gasto ÷ limite. Orçamentos importados ou baixados mantêm o tipo.
- Textos, pastas de backup (WebDAV, Drive, pasta local, recibos) e nomes de arquivos exportados usam "Groschen".
  Identificadores internos (pacote, preferências, chaves do Keystore, tarefas agendadas) continuam "actua".

Verificação final (Tarefa 10), sem emulador:
`./gradlew assembleDebug testInstrumentedUnitTest lintDebug compileInstrumentedAndroidTestKotlin` → sucesso;
335 classes de teste JVM sem falha; lint com 0 erros. Os testes instrumentados novos e alterados compilam,
mas **não foram executados**.

## Pendente

1. **Com emulador ou aparelho:** `./gradlew connectedInstrumentedAndroidTest` completo; instalar o APK de debug
   ao lado do Actua e conferir que os dois abrem; capturas da tela inicial (orçamento novo), da tela de
   orçamento e de Ajustes → Sobre em `docs/superpowers/captures/parte-1/`.
2. Feito: `parte-1-base` e `pluggy-direto` mescladas em `main` (2026-12-16).
3. Partes 2 a 5 (abaixo).

## Funções do Organizze que o Actua não tem (para as Partes 2 a 5)

Compras parceladas no cartão; fatura como tela própria (pagar, ajustar, mover compra
entre faturas); lançamentos pendentes e não pagos, saldo previsto e conciliação previsto ×
realizado; equilíbrio financeiro (categorias essenciais × renda); investimentos
(patrimônio, posições, renda fixa, movimentações). O Actua já tem cartões com
fechamento e vencimento, importação por notificação, Pluggy (pelo servidor Actual),
etiquetas, anexos, relatórios, IA opcional e pt-BR.

## Ferramentas e linha de base (Parte 1, Tarefa 1)

- JDK 25: OpenJDK 25.0.5.1 do conda-forge (`conda.anaconda.org`), extraído em `/opt/jdk25`.
  O download automático do Gradle (api.foojay.io) e os binários do GitHub não estão liberados na rede da nuvem.
- Android SDK em `/opt/android-sdk`: `platforms;android-37.0`, `build-tools;37.0.0`, `platform-tools`
  (exige o host `dl.google.com`, liberado no ambiente de nuvem "groschen").
- `local.properties` com `sdk.dir=/opt/android-sdk` (ignorado pelo Git).
- O Maven Central devolve 429 com muitos downloads paralelos. Rodar com
  `--max-workers=2 -Dorg.gradle.internal.repository.max.retries=8 -Dorg.gradle.internal.repository.initial.backoff=2000`
  até o cache do Gradle estar cheio.
- Linha de base no merge `e37ad5c3`, antes de qualquer mudança:
  `./gradlew assembleDebug testPlaystoreInstrumentedUnitTest lintPlaystoreDebug` → sucesso;
  2.366 testes JVM, 0 falhas; lint com 0 erros.
- Sem emulador neste ambiente: testes instrumentados e capturas ficam para um aparelho ou um emulador fora daqui.

## Pluggy sem servidor (branch `pluggy-direto`)

Design: `docs/superpowers/specs/2026-12-16-groschen-pluggy-direto-design.md`.
Plano: `docs/superpowers/plans/2026-12-16-groschen-pluggy-direto.md` (8 tarefas, todas feitas).

- O app chama `api.pluggy.ai` direto (Meu Pluggy, credenciais do próprio usuário) e monta o mesmo JSON
  do servidor Actual (`PluggyFeed`, tradução MIT de `app-pluggyai.ts`); leitor, regras, deduplicação e
  writers são os de sempre. API conferida no SDK oficial `pluggy-sdk` 0.98 (docs.pluggy.ai não abre na nuvem):
  transações por `/v2/transactions` com cursor.
- Credenciais em `groschen_pluggy` (JSON criptografado com a chave `groschen_pluggy_secret` do Keystore),
  fora dos backups do Android e do backup de ajustes.
- `PluggyRouting`: aparelho quando há credenciais nele ou não há servidor; senão, servidor como antes.
- Telas: seção Pluggy.ai em Sincronização Bancária mostra a nota "Guardado só neste aparelho", o link do
  Meu Pluggy e "Remover do aparelho". Orçamento local sincroniza bancos ao abrir o app.
- `PluggyDailySync` (`groschen-pluggy-daily`): 24 h, com rede, sem notificação.

Verificação (sem emulador): `assembleDebug testInstrumentedUnitTest lintDebug compileInstrumentedAndroidTestKotlin`
→ sucesso; 2.395 testes JVM, 0 falhas; lint 0 erros. APK de debug `groschen-0.1.0-pluggy-direto-debug.apk`
(v2, `io.github.cmasterzinart.groschen.debug`).

Precisa de aparelho:
1. `connectedInstrumentedAndroidTest` (novos: `PluggyCredentialStoreTest`, `DevicePluggyBankSyncTest`,
   `BankSyncPluggyDeviceTest`, `PluggyDailySyncTest`).
2. Primeiro teste real com uma conta do Meu Pluggy: descobrir contas, vincular, sincronizar, conferir
   valores de conta corrente e cartão (cartão: compras como saída).

## Versão 0.2.0 (branch `versao-0-2`, 2026-12-18)

- Saldo do Pluggy no aparelho: `PluggyFeed.accountTotalCents` soma `bankData.automaticallyInvestedBalance` (Mercado Pago).
- Aviso "Igualar ao banco" (`BankBalanceNotice`, `bankBalanceDifference`) com ajuste de conciliação confirmado.
- Cofrinhos: `PluggyInvestmentFeed`, contas `investment:<id>` com fonte `pluggyai`; rendimento diário
  (`InvestmentSync.yieldCents`, `groschen-yield-<data>`), pareamento de transferências
  (`InvestmentSync.pairTransfers` em `ActuaRepository.linkInvestmentTransfers`), seção Cofrinhos no Início.
- Design: `AccentPalette.Groschen` padrão, `tnum` na tipografia, ícone `groschen_launcher_*`, capturas
  Robolectric em `docs/superpowers/captures/0.2` (`-Pcapturas` regrava).

Precisa de aparelho: `DevicePluggyBankSyncTest.investmentYieldRecordedOncePerDay` e `BankBalanceNoticeTest`
(só compilados aqui), e o primeiro teste real com o Mercado Pago: conferir o saldo, se os cofrinhos aparecem
em "Descobrir contas" e se a aplicação vira transferência.

## Versão 0.3.0 (branch `versao-0-3`, 2026-12-18)

- Categorias do banco: `BankCategories.fromRaw` lê `categoryId`/`category` do `raw_synced_data`;
  `BankCategoryMap` (preferência `groschen-bank-category-map`) é aplicado em `BankSyncService` na inserção,
  depois das regras; `ActualTransactionWriter.setCategories` faz o "Aplicar" em lote; tela em Ajustes.
- Cofrinhos pelo extrato: `CofrinhoStatement` (preferência `groschen-cofrinho-keywords`, padrões quando ausente,
  `[]` desliga), marca `Transaction.isCofrinhoStatement` em contas correntes do Pluggy.
- Valor rendendo: `PluggyFeed.investedCents` → `InvestedBalanceStore` (só no aparelho, fora de backups).
- Tela `CofrinhosScreen` (`DetailDestination.Cofrinhos`), aberta pelo Início e pelo menu de Contas;
  capturas em `docs/superpowers/captures/0.3`.

Precisa de aparelho: `DevicePluggyBankSyncTest.pluggyCategoryMapCategorizesNewRows`,
`offBudgetPluggyRowStaysUncategorized` e `BankCategoryApplyTest` (só compilados aqui), e conferir com o Mercado Pago
real quais categorias chegam e se os cofrinhos aparecem em "Descobrir contas" ou só no extrato.

## Versão 0.4.0 (branch `versao-0-4`, 2026-12-23)

Guia e decisões em `docs/MERCADO_PAGO.md`; pesquisa das APIs em `docs/MERCADO_PAGO_CAPACIDADES.md`.

- Domínio novo em `data/bank/institution` (funções puras): `Institutions`, `BankBalance`, `StatementReader`, `Pots`, `Yields`,
  `InstallmentPlans`, `RefundMatcher`, `OwnMoves`, `ProviderIds`, `BankPanels`, `BankDiagnostics`, `CdiClient`.
- `BankSyncService` devolve `snapshots` e `outcomes`; `ActuaRepository.bankPanel` monta o painel. Telas em `ui/bankpanel`,
  rotas em `BankPanelRoute`.
- `PluggyFeed.accountTotalCents` não soma mais o auto-investido. O aviso "Igualar ao banco" continua para os outros bancos.
- Textos em `strings_bank_panel.xml`, nos 9 idiomas. Capturas em `docs/superpowers/captures/0.4` (`-Pcapturas` regrava).
- Erros da 0.3 corrigidos: ver `CHANGELOG.md`.

Os testes da sincronização e do repositório rodam na JVM com SQLite real (`LocalBankSyncTest`, `BankPanelRepositoryTest`).
Precisa de aparelho: `connectedInstrumentedAndroidTest` (só compilado aqui) e o roteiro de `docs/MERCADO_PAGO_VALIDACAO.md`,
começando pela relação entre `balance` e `automaticallyInvestedBalance` e pela fonte dos cofrinhos.

## Versão 0.4.1 (branch `versao-0-4-1`, 2026-12-23)

Base: diagnóstico anônimo real da 0.4.0 (5 reservas, 5 contratos, 219 linhas, sem cartão nem investimento). O arquivo não está
no repositório; a fixture `SyntheticMercadoPago` tem a mesma forma com dados inventados.

- Domínio: `PotHistory` (`PotTracker`, `PotEvolution`, `PotSuggestions`), `NetWorth`, `Loans`, `PixContacts`, `HomeBank`.
- `ActuaRepository.recordPots` grava as mudanças após cada sincronização, sob `BankSyncLock`; `bankPanels` lê todos os bancos.
- Telas: `PotDetailScreen`, `PotsOverviewItems`, `WorthCard`, `LoansTab`, `PixContactsScreen`, `EvolutionChart`, `HomeBankSections`.
- Textos novos em `strings_cofrinhos_credit.xml`, nos 9 idiomas.
- Os 7 testes instrumentados que falhavam desde a 0.3 tinham expectativas do Actua (pacote, rótulo, ordem dos ícones, layout) ou
  fixture incompleta (`zero_budgets`). Nenhuma verificação foi retirada.

Falta com conta real: valores dos cofrinhos, relação com o saldo, nome dos 63 tipos desconhecidos e documento nas contrapartes do Pix.

## Versão 0.4.2 (branch `versao-0-4-2`, 2026-12-23)

Regras em `docs/CLASSIFICACAO_FINANCEIRA.md`.

- `data/finance/MoneyFlow.kt`: classificação única. `BankKinds` dá o tipo do banco a cada linha (`Transaction.bankKind`, `ActualTransaction.bankKind`).
- Orçamento de acompanhamento: `TrackingMonth` (modelo puro) e `TrackingBudgetContent`; a tabela continua no menu ("Plan"/"Table", preferência própria).
- `CategoryAssistant` + `CategoryReviewScreen`: revisão em lote; `ActualTransactionWriter.undoCategories` só desfaz o que não mudou depois.
- `BrazilianCategories`: orçamento novo em português e migração opcional (só nomes padrão intocados, mesmos ids).
- `PrivacyText` + `ui/components/PrivateText.kt`: as telas importam este `Text`, que oculta CPF e CNPJ. Use-o em telas novas; campos de edição mostram o valor guardado.
- Cofrinho ausente: `WorthDoubt.ABSENT_POT` e `PotSettings.closed`. `HomeBank` herda as dúvidas de `NetWorth`.
- Textos: `strings_groschen_042.xml` nos 9 idiomas; `strings_ui_extracted.xml` só em inglês e pt-BR (antes eram fixos em inglês).

Falta com conta real: conferir as descrições dos rendimentos e quais nomes de categoria o Pluggy envia.
