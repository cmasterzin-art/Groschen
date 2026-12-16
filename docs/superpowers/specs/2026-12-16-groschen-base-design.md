# Groschen — Parte 1: Base do app (design)

Data: 2026-12-16 · Status: aprovado para planejamento

## Intenção

Groschen é um app pessoal de finanças para Android, para uso próprio, com tudo o que o
Organizze oferece. Ele nasce de um fork do **Actua** (github.com/azimul-kabir/actua,
GPL-3.0), um cliente Kotlin/Compose do Actual Budget que já cobre boa parte do Organizze.

O Organizze serve só como **referência de funcionalidades**: quais telas e capacidades
existem. Nenhum código, recurso gráfico, texto ou identidade visual dele entra no projeto.
O material descompilado dele não é fonte de código.

A Parte 1 cria a fundação: o fork renomeado, sem as partes comerciais do Actua, com o
**modo de acompanhamento (estilo Organizze)** como padrão e uma tela inicial no estilo
Organizze. As partes seguintes (cada uma com design próprio) são:

2. Cartão completo: compras parceladas e fatura como tela própria (pagar, ajustar, mover compra).
3. Lançamentos pendentes, saldo previsto e conciliação previsto × realizado.
4. Equilíbrio financeiro (parcela da renda em gastos essenciais).
5. Investimentos (patrimônio, posições, renda fixa).

## Objetivos

- Um APK instalável chamado **Groschen**, com pacote próprio, que convive com o Actua no
  mesmo aparelho.
- Um orçamento recém-criado nasce no modo de acompanhamento (`budgetType = "tracking"`).
  A tela de orçamento fala em "limite de gastos", com uma barra de uso por categoria.
- A tela inicial padrão mostra: saldo geral, receitas e despesas do mês, contas, cartões
  (fatura aberta e vencimento) e limites de gastos, com o botão de novo lançamento sempre
  visível.
- Tudo o que o Actua já faz continua funcionando: modo offline, servidor Actual opcional,
  Pluggy, importação por notificação, leitura de recibos, IA opcional, widgets, backups
  e pt-BR.

## Fora do escopo (Parte 1)

- Parcelamento, tela de fatura, pendentes e previsão, equilíbrio financeiro e
  investimentos (Partes 2 a 5).
- Uma identidade visual nova. Nesta fase o visual segue o tema do Actua; o ícone é provisório.
- Publicação na Play Store, ou em qualquer loja.

## O que não pode acontecer

- Copiar qualquer coisa do Organizze além da ideia das funções.
- Quebrar a compatibilidade com o formato do Actual Budget (CRDT, protobuf, Merkle,
  datas YYYYMMDD, centavos inteiros). Isso impediria sincronizar com um servidor Actual.
- Perder dados de um orçamento existente, ou mudar o tipo de orçamento de quem já tem um.
- Remover os créditos exigidos pela GPL (LICENSE, NOTICE.md).
- Apagar ou enfraquecer testes para fazer o build passar.

## Restrições

- Licença GPL-3.0 herdada. O repositório Groschen fica sob GPL-3.0, com crédito ao Actua
  (Azimul Kabir), ao Actuali (Matt Farrell) e ao Actual (James Long), mais uma nota de
  que o Groschen é um fork modificado.
- Ferramentas do Actua: AGP 9.5, Kotlin 2.5, compileSdk/targetSdk 37, minSdk 28, bytecode
  Java 17, daemon Gradle no JDK 25 (`gradle/gradle-daemon-jvm.properties`). A máquina hoje
  só tem Java 8 no PATH: é preciso instalar um JDK e o Android SDK 37.
- Valores em `Long` (centavos). Escritas sincronizadas passam pelos writers existentes e
  por `applyLocalMessages`.
- Validação: `assembleDebug`, testes JVM e lint da variante usada (ver "Variantes" abaixo).
  O trabalho continua num ambiente de nuvem; build, testes e emulador rodam lá ou no
  GitHub Actions, e capturas reais só existem onde houver emulador disponível.

## Abordagens consideradas

1. **Fork do Actua, renomeado e completado com as funções do Organizze (escolhida).**
   Parte de um app maduro (cerca de 2.280 commits) que já tem cartões, Pluggy e importação
   por notificação. O custo é herdar o modelo do Actual Budget e trabalhar dentro dele.
2. **App novo do zero, com o Actua só como referência.** Teria um modelo de dados sob
   medida, mas exigiria meses para chegar aonde o Actua já está.
3. **Só renomear e traduzir o Actua.** Fica pronto em poucos dias, mas não chega perto do
   Organizze.

O usuário escolheu a abordagem 1 e o **estilo Organizze** como modelo de orçamento padrão.
Os envelopes continuam disponíveis como modo avançado.

## Decisões de como fazer

Decididas pelo usuário:
- Base: fork do Actua.
- Modelo padrão: acompanhamento (estilo Organizze); envelopes como opção.
- Ordem das partes: 1 → 5, conforme a lista acima.

Decisões minhas (podem ser corrigidas):
- **Histórico:** juntar `upstream/main` ao `main` do Groschen com
  `--allow-unrelated-histories`, numa branch de trabalho. Isso preserva o histórico e a
  autoria do Actua (bom para a GPL) e permite trazer correções futuras com `git merge upstream/main`.
- **Pacote e identificadores:** só o `applicationId` muda, para
  `io.github.cmasterzinart.groschen`. O `namespace` e o pacote Kotlin
  (`com.azimulkabir.actua`) **ficam como estão**: renomear milhares de arquivos faria quase
  toda correção futura do Actua conflitar no `git merge upstream/main`. Isso não aparece
  para o usuário. Nome do app: "Groschen"; nas builds de debug, "Groschen Debug". Esquema de
  deep link: `groschen://`. Os textos visíveis que dizem "Actua" passam a dizer "Groschen",
  exceto nos créditos. Esquemas de redirecionamento OAuth (`com.azimulkabir.actua:/...`)
  acompanham o novo `applicationId`.
- **Backup no Google Drive:** o client OAuth do Actua está preso ao pacote e à assinatura
  dele e não funciona no Groschen. O client ID padrão sai, e o Drive passa a usar o campo
  "client ID personalizado" que já existe em Backups; sem ele, o Drive fica indisponível
  com uma explicação. Backups locais e por WebDAV continuam funcionando sem mudanças.
- **Variantes:** remover o flavor `playstore` e criar um único flavor `pessoal`, ou nenhum,
  conforme o que der menos atrito no Gradle; decisão do construtor. Sai a dependência
  `billing`. A leitura de recibos (ML Kit) fica.
- **Extras de apoiador:** `SupportBillingManager` e o bloqueio dos extras saem; todos os
  extras (ícones, cores, temas, estilos de widget e comemorações) ficam liberados. A página
  "Apoie o Actua" vira uma página "Sobre" com os créditos.
- **Removidos:** workflows de Discord, Play Store e release na Play; `fastlane/` (metadados
  da loja); a nota "What's new" que lê changelogs da Play. Ficam o CI de build e testes
  e os workflows de paridade, se rodarem sem segredos.
- **Documentos do projeto:** `README.md`, `AGENTS.md` e `CLAUDE.md` reescritos para o
  Groschen: app pessoal, sem fluxo obrigatório de issue e PR, sem Play Store, e as regras
  de dados e sincronização mantidas na íntegra. `PRIVACY.md` e `TERMS.md` são ajustados ou
  removidos, pois não há publicação.
- **Modo padrão:** só o `BudgetFileManager.createBudget` (e o equivalente para orçamentos
  criados no servidor, se houver) grava `budgetType = "tracking"` no orçamento novo, pelo
  caminho de preferências sincronizadas. Orçamentos existentes e importados não mudam.
- **Textos do modo de acompanhamento:** em pt-BR, "Orçado" vira "Limite" e a coluna de
  saldo vira "Restante", apenas quando `isTracking`. Os envelopes mantêm os textos atuais.
- **Tela inicial:** usar o sistema existente de layout configurável (`HomeLayout`,
  `CustomizeHomeScreen`) e definir um layout padrão "Groschen" com estes blocos, nesta
  ordem: saldo geral; receitas e despesas do mês; contas; cartões (fatura aberta e
  vencimento, pelos dados de `CreditCardStatus`); limites de gastos (categorias com limite,
  ordenadas por % de uso). Um bloco que ainda não existir é criado reaproveitando os
  componentes e as projeções atuais (`HomeDashboardProjection`). Quem já personalizou a
  tela inicial mantém o próprio layout.
  Regras com o `HomeLayoutPlanner` atual: no modo de acompanhamento, "Pronto para orçar"
  (conceito de envelopes) deixa de ser fixo e fica oculto. As demais seções existentes
  (favoritos, próximos, relatórios, atividade recente etc.) continuam disponíveis, abaixo
  dos cinco blocos e **ocultas por padrão**, e podem ser ativadas em Personalizar. Para
  orçamentos de envelopes, o layout padrão do Actua não muda. O planner, o codec e os
  testes deles são ajustados para isso.
- **Definições dos números da tela inicial (aprovadas pelo usuário):**
  - *Saldo geral* = soma dos saldos das contas abertas que não são cartão de crédito,
    incluindo contas fora do orçamento (poupança etc.). A dívida dos cartões não é
    descontada; ela aparece no bloco de cartões.
  - *Contas* = todas as contas abertas que não são cartão.
  - *Receitas e despesas do mês* excluem transferências entre contas e pagamentos de
    fatura. Uma compra no cartão conta como despesa na data da compra. A Parte 2 pode
    mudar isso para o mês da fatura.
  - Um cartão é uma conta com configuração de cartão (`CreditCardConfig`).
- **Assinatura:** debug com a chave padrão. Uma chave de release do Groschen fica para
  quando houver release; ela nunca vai para o Git nem para o chat.
- **Versão:** `versionName = "0.1.0"`; `versionCode` recomeça em 1.

## Critérios de pronto

- O repositório Groschen tem o código do Actua com o histórico, renomeado, com build e
  testes JVM passando, e lint sem erros novos.
- O APK de debug instala como "Groschen Debug" ao lado de um Actua, sem conflito.
- Um orçamento local novo abre no modo de acompanhamento, com os textos de limite.
- Um orçamento de envelopes existente continua em envelopes, com os dados intactos.
- A tela inicial de uma instalação nova mostra os cinco blocos acima.
- Nenhuma referência ao billing ou à Play Store fica no código ativo; a GPL e os créditos
  estão presentes.
- Capturas reais do app no emulador (tela inicial, orçamento, ajustes), com os limites
  declarados.

## Deixado ao construtor

- A verificação de que nenhum texto visível ou identificador externo (applicationId,
  esquemas, autoridades de provider, nomes de arquivo exportado) ainda diz Actua.
- Como tratar workflows de paridade que dependem de checkouts externos.
- Ajustes pequenos de texto em outros idiomas além de pt-BR e en.
