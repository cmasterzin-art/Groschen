# Groschen

**App pessoal de finanças para Android, em Kotlin e Jetpack Compose.**

Groschen é um fork modificado do [Actua](https://github.com/azimul-kabir/actua), de Azimul Kabir, que por sua vez é um cliente Android do [Actual Budget](https://actualbudget.org/) baseado no [Actuali](https://github.com/MattFaz/actuali), de Matt Farrell. É um projeto pessoal, sem loja, sem compras e sem anúncios.

O objetivo é ter no celular as funções de um app de controle financeiro completo (o Organizze serve só de referência para *quais* funções existem; nada dele é copiado) sem perder a compatibilidade com o Actual Budget.

## O que muda em relação ao Actua

- Identidade própria: `io.github.cmasterzinart.groschen`, nome "Groschen", esquema `groschen://`. Instala ao lado do Actua sem conflito.
- Sem Google Play: sem cobrança, sem avaliação no app, sem prompts de apoio. Ícones do app, cores de destaque, temas Catppuccin, estilos de widget, ícones Lucide, saudação e comemorações ficam liberados para todos.
- Backup no Google Drive só com um client ID OAuth seu (Configurações → Backups); o Groschen não traz um client ID próprio.
- Conexão com bancos brasileiros pelo Pluggy direto do celular, sem servidor (veja abaixo).
- Orçamentos novos podem começar no modo de acompanhamento (receitas, despesas e limites por categoria), e a tela inicial ganha seções no estilo de um app de controle de gastos. Orçamentos existentes ou importados nunca mudam de tipo.

## Começar sem servidor

Toque em **Começar neste aparelho** e dê um nome ao orçamento. No primeiro uso, o Groschen abre o **Início** e oferece duas opções. Com **Criar conta manual**, você informa o saldo inicial e já pode registrar gastos sem internet. Com **Conectar pelo Meu Pluggy**, você importa lançamentos quando houver conexão. Dá para vincular uma conta manual ao banco depois.

O saldo geral reúne as contas abertas, sem os cartões. O resultado do mês mostra receitas menos despesas no mês selecionado. Uma compra no cartão entra na data da compra. A transferência que paga a fatura não conta como outra despesa. Os relatórios ficam em **Gerenciar** na configuração inicial local. Quem já escolheu as abas ou a página inicial mantém sua configuração.

Para proteger um orçamento local em caso de perda do aparelho, faça backups periódicos. A conexão bancária não é um backup do orçamento.

Veja a [análise de usabilidade e o roteiro de validação](docs/EXPERIENCIA_LOCAL.md).

## Conectar seu banco (Pluggy, grátis)

O Groschen baixa os lançamentos das suas contas e cartões direto da API do [Pluggy](https://pluggy.ai), pelo **Meu Pluggy** (uso pessoal, grátis, até 5 conexões). Não precisa de servidor Actual nem de computador ligado.

1. Crie uma conta grátis em [dashboard.pluggy.ai](https://dashboard.pluggy.ai).
2. No painel, crie uma aplicação e copie o **Client ID** e o **Client Secret**.
3. Conecte cada banco pelo conector **Meu Pluggy** (o [guia do Pluggy](https://docs.pluggy.ai/pt/docs/guides/meu-pluggy-personal-use) mostra o caminho) e copie o **Item ID** de cada conexão.
4. No orçamento local, escolha **Conectar pelo Meu Pluggy** no Início se for sua primeira conta ou em **Contas → +**. Cole o Client ID, o Client Secret e os Item IDs separados por vírgulas e salve.
5. Toque em "Descobrir contas" e vincule cada conta do banco a uma conta do Groschen.

Para buscar os lançamentos, puxe a lista de **Contas** para baixo. O app também tenta sincronizar ao abrir (se ativado) e diariamente em segundo plano com internet.

- No modo local, o Groschen criptografa as credenciais com uma chave do Android Keystore e as envia diretamente ao Pluggy para autenticação. Elas ficam fora dos backups. **Remover do aparelho** apaga as credenciais compartilhadas pelos orçamentos deste dispositivo e cancela a importação diária. Os lançamentos importados permanecem.
- Quando o banco pedir para renovar o consentimento, a conta mostra "Renove a conexão com <banco> no Meu Pluggy"; os outros bancos continuam sincronizando.
- Orçamentos locais nunca usam uma sessão do Actual para conectar bancos. Em um orçamento sincronizado com o Actual, as credenciais do aparelho têm prioridade. Sem elas, o app pode usar as credenciais do servidor conectado.

### Quanto posso gastar hoje? (0.5.0)

- **Sugestão de gasto diário no Início:** calcula quanto você pode gastar por dia até o fim do mês considerando apenas o dinheiro já disponível, os compromissos em aberto e a margem de segurança escolhida, sempre arredondando para baixo em centavos.
- **Ver cálculo:** mostra saldo disponível, pagamentos reservados, margem de segurança editável e a projeção dia a dia (sem a entrada vs com a entrada prevista). Permite corrigir vencimentos ou remover previsões duplicadas com efeito imediato.
- **Calendário de previsão e conciliação:** acompanha cada compromisso nos estados **Previsto**, **A conferir** e **Pago**. Em caso de ambiguidade ou dúvida sobre saldo/cofrinhos/crédito, o app suspende a sugestão e exibe o motivo. Desfazer uma associação preserva o lançamento original no extrato.
- **100% local e compatível com o Actual:** preferências, vínculos e ajustes ficam apenas em `preferences` (`groschen-forecast-*`), sem alterar o esquema do banco nem criar lançamentos fictícios.

### Orçamento que mostra o mês (0.4.2)

<img src="docs/superpowers/captures/revisao-design/orcamento-claro.png" width="200" alt="Orçamento em modo claro"> <img src="docs/superpowers/captures/revisao-design/orcamento-escuro.png" width="200" alt="Orçamento em modo escuro"> <img src="docs/superpowers/captures/revisao-design/revisao-categorias-claro.png" width="200" alt="Revisão de categorias">

- **O mesmo mês em todas as telas:** Início, Contas, Orçamento e relatórios usam uma só classificação. Resgates, aplicações e transferências próprias não contam como receita nem despesa; o que não tem categoria aparece separado, com entradas, saídas e resultado. As regras estão em [docs/CLASSIFICACAO_FINANCEIRA.md](docs/CLASSIFICACAO_FINANCEIRA.md).
- **Limites opcionais:** cada categoria mostra o gasto real, o mês anterior e, se você quiser, um limite com barra e alerta. A tabela continua no menu do Orçamento, e o modo de envelopes não mudou.
- **Revisar em lote:** as movimentações sem categoria vêm agrupadas por pessoa ou loja, com sugestão, prévia e desfazer.
- **Brasil por padrão:** em português, R$ 1.234,56, 21/12/2026 e categorias brasileiras para orçamentos novos. CPF e CNPJ não aparecem na tela.

### Cofrinhos do Mercado Pago, um por um (0.4.1)

Cada cofrinho reservado no banco aparece com nome, saldo, meta, histórico e movimentações. O Groschen só soma os cofrinhos ao saldo depois que você confirma, em **Conferir o patrimônio**, se eles já estão incluídos. A aba **Crédito** mostra contratos, saldo devedor e próximas parcelas, e o Início ganhou patrimônio líquido, cofrinhos e compromissos.

<img src="docs/superpowers/captures/revisao-design/cofrinhos-consolidado-claro.png" width="200" alt="Cofrinhos em modo claro"> <img src="docs/superpowers/captures/revisao-design/cofrinho-detalhe-escuro.png" width="200" alt="Um cofrinho em modo escuro"> <img src="docs/superpowers/captures/0.4.1/mp-credito-claro.png" width="200" alt="Crédito em modo claro">

Detalhes em [docs/COFRINHOS_MERCADO_PAGO.md](docs/COFRINHOS_MERCADO_PAGO.md) e [docs/CREDITO_MERCADO_PAGO.md](docs/CREDITO_MERCADO_PAGO.md).

### Painel do Mercado Pago (0.4)

Tocar em uma conta vinculada do Mercado Pago abre um painel com visão geral, extrato, cofrinhos, rendimentos, crédito e cartão. Cada valor diz se veio do banco, se foi calculado pelo extrato ou se é uma estimativa.

<img src="docs/superpowers/captures/revisao-design/mp-visao-geral-claro.png" width="200" alt="Visão geral do Mercado Pago em modo claro"> <img src="docs/superpowers/captures/revisao-design/mp-cofrinhos-escuro.png" width="200" alt="Cofrinhos em modo escuro"> <img src="docs/superpowers/captures/revisao-design/mp-cartao-claro.png" width="200" alt="Cartão em modo claro">

- **Dinheiro rendendo:** a 0.2 e a 0.3 somavam esse valor ao disponível, o que podia contar o mesmo dinheiro duas vezes. A 0.4 usa o maior dos dois e pede que você confirme em **Confirmar o saldo**. Se aparecer uma diferença igual ao valor rendendo, faça isso antes de criar um ajuste.
- **Diferença de saldo:** o painel mostra o valor do banco, o do Groschen e as causas possíveis. Nada é gravado sem a sua confirmação.
- **Diagnóstico da conexão:** em **Sincronização bancária**, mostra o que cada conexão entrega e salva um arquivo técnico anônimo.

Guia completo em [docs/MERCADO_PAGO.md](docs/MERCADO_PAGO.md), o que cada API oferece em [docs/MERCADO_PAGO_CAPACIDADES.md](docs/MERCADO_PAGO_CAPACIDADES.md) e o roteiro de conferência em [docs/MERCADO_PAGO_VALIDACAO.md](docs/MERCADO_PAGO_VALIDACAO.md).

### Cofrinhos

**Descobrir contas** também lista os cofrinhos e outros investimentos de cada banco, marcados como "Cofrinho/investimento". Ao vincular, o cofrinho vira uma conta fora do orçamento:

- cada aplicação entra como dinheiro que entrou e cada resgate como dinheiro que saiu;
- quando a mesma movimentação aparece na conta corrente, as duas viram uma transferência e não contam como gasto. A categoria da conta corrente é mantida, como no Actual, porque o dinheiro sai do orçamento;
- o rendimento é registrado sozinho como "Rendimento" quando é pequeno: até 0,1% do saldo por dia desde a última sincronização, no máximo 1%. Isso só acontece se nenhuma movimentação nova chegou nessa sincronização. Diferenças maiores aparecem no aviso **Igualar ao banco**;
- o Início mostra o total guardado e quanto entrou, saiu e rendeu no mês.

Se o seu banco não oferecer investimentos pelo Meu Pluggy, a busca diz "Nenhum cofrinho encontrado para" e o nome do banco. As outras contas continuam normais.

### Categorias do banco (0.3)

O Pluggy manda uma categoria em inglês para cada transação (por exemplo "Food and drinks" ou "Transfer - PIX"). Em **Ajustes → Categorias do banco**, escolha a categoria do orçamento para cada uma. O app já sugere uma quando o nome combina. Depois de **Salvar**, as transações novas que chegam sem categoria recebem a escolhida. Suas regras continuam valendo primeiro, e nada que já tem categoria é trocado. Contas fora do orçamento, transferências e divisões ficam de fora. **Aplicar às transações sem categoria** preenche as antigas, depois de mostrar quantas são.

### Tela Cofrinhos (0.3)

Toque no bloco Cofrinhos do Início, ou em **Contas → ⋮ → Cofrinhos**. A tela mostra, mês a mês:

- cada cofrinho vinculado, com saldo e quanto entrou, saiu e rendeu;
- os cofrinhos reconhecidos pelo extrato da conta corrente: quanto você guardou e retirou no mês, e o total guardado desde a transação mais antiga importada. Esse total é a soma do que foi importado, não o saldo do banco;
- o valor que o banco informa como rendendo, com a data da última sincronização. A relação dele com o saldo está explicada no painel do Mercado Pago.

O extrato é lido por palavras: por padrão cofrinho, reserva, reservado, caixinha e dinheiro guardado, sem diferença entre maiúsculas e acentos. Mude em **Palavras do extrato**; deixar vazio desliga.

<img src="docs/superpowers/captures/revisao-design/cofrinhos-claro.png" width="240" alt="Tela Cofrinhos em modo claro"> <img src="docs/superpowers/captures/revisao-design/categorias-do-banco-escuro.png" width="240" alt="Categorias do banco, modo escuro">

### Visual

A versão 0.2 traz paleta própria, em verde e cobre, com contraste AA no claro e no escuro. Ela também traz algarismos de largura fixa nos valores e um ícone novo. A paleta violeta do Actua continua em **Ajustes → Cor de destaque**.

<img src="docs/superpowers/captures/revisao-design/inicio-completo-claro.png" width="240" alt="Início em modo claro"> <img src="docs/superpowers/captures/revisao-design/lancamentos-conta-escuro.png" width="240" alt="Conta com aviso do banco, modo escuro">

## Funções herdadas do Actua

- Conexão com um servidor Actual (senha ou OpenID), com orçamentos offline e sincronização criptografada, ou orçamentos locais sem servidor.
- Orçamento por envelopes ou acompanhamento, metas, automações `#template`.
- Lançamentos com divisões, transferências, conciliação, filtros, regras e categorização automática como no Actual.
- Leitura de recibos no aparelho (ML Kit), importação de CSV, OFX, QFX, QIF, CAMT.053, XLSX, PDF, SMS e notificações.
- Agendamentos, calendário de contas, cartões de crédito, empréstimos.
- Relatórios e painéis, widgets, atalhos, bloqueio do app e backups criptografados (aparelho, Google Drive ou WebDAV).
- IA opcional, desligada até você informar sua própria chave ou servidor local.

A lista completa está em [docs/FEATURES.md](docs/FEATURES.md) e a compatibilidade com o Actual em [BACKEND_PARITY.md](BACKEND_PARITY.md).

> [!CAUTION]
> O Groschen grava alterações no seu orçamento sincronizado do Actual. Faça backup antes de conectar um cliente novo.

## Como compilar

Requisitos: JDK 25 (o daemon do Gradle usa o toolchain de `gradle/gradle-daemon-jvm.properties`), Android SDK 37 e um `local.properties` com `sdk.dir=`. O app roda no Android 9 ou mais novo.

```sh
./gradlew assembleDebug                      # APK de debug ("Groschen Debug")
./gradlew testInstrumentedUnitTest lintDebug # testes JVM e lint
./gradlew connectedInstrumentedAndroidTest   # testes no aparelho/emulador
```

Para um APK de release assinado, defina `GROSCHEN_KEYSTORE_PATH`, `GROSCHEN_KEYSTORE_PASSWORD`, `GROSCHEN_KEY_ALIAS` e `GROSCHEN_KEY_PASSWORD` no ambiente e rode `./gradlew assembleRelease`. A chave e as senhas nunca vão para o Git.

Orientações para quem mexe no código (inclusive agentes): [AGENTS.md](AGENTS.md).

## Créditos e licença

- [Actua](https://github.com/azimul-kabir/actua), de Azimul Kabir (GPL-3.0), base direta deste fork.
- [Actuali](https://github.com/MattFaz/actuali), de Matt Farrell (MIT).
- [Actual Budget](https://github.com/actualbudget/actual), de James Long e colaboradores (MIT). A conversão dos dados do Pluggy é uma tradução do código do servidor do Actual (veja `NOTICE.md`).

Os demais créditos estão em [NOTICE.md](NOTICE.md). O Groschen não é afiliado nem endossado por nenhum desses projetos.

O Groschen é software livre sob a [GNU General Public License v3.0](LICENSE).
