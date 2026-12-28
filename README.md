# Groschen

**App pessoal de finanças para Android, em Kotlin e Jetpack Compose.**

Groschen é um fork modificado do [Actua](https://github.com/azimul-kabir/actua), de Azimul Kabir, que por sua vez é um cliente Android do [Actual Budget](https://actualbudget.org/) baseado no [Actuali](https://github.com/MattFaz/actuali), de Matt Farrell. É um projeto pessoal, sem loja, sem compras e sem anúncios.

O objetivo é ter no celular as funções de um app de controle financeiro completo (o Organizze serve só de referência para *quais* funções existem; nada dele é copiado) sem perder a compatibilidade com o Actual Budget.

## No dia a dia com a 0.9.0

1. **Por onde começo?** No **Início → Central de ações**, veja primeiro os três grupos mais urgentes. Toque num grupo para abrir a tela de origem; use **Ver mais** para os outros. A central acompanha o mês de hoje, mesmo quando você consulta outro mês no orçamento. “Verificação incompleta” não significa que está tudo em dia.
2. **Posso fazer essa compra?** Em **Início → Ver cálculo → Plano de gastos**, abra **Ver plano e simular uma compra**. Informe o valor e a data para comparar antes e depois: a compra pode caber, passar do valor livre da semana ou deixar faltar dinheiro para o mês. O plano usa até sete dias ou vai até a próxima entrada prevista, sem ultrapassar o mês. Reserva todos os compromissos abertos do mês e a margem de segurança; salário futuro não vira saldo disponível. A simulação não cria lançamento.
3. **Esse débito pagou esta conta?** No **Resumo** do painel da conta bancária, abra **Conferir pagamentos → Procurar pagamento para comparar**. Com dados utilizáveis, um possível vínculo leva ao compromisso no calendário. Compare conta, valor e data antes de **Confirmar associação**. Até lá, o compromisso continua reservado. Desfazer devolve a reserva sem apagar o débito. Se a informação mudou enquanto você conferia, revise de novo. Não é uma função para mesclar ou excluir lançamentos; dados parciais, antigos ou sem origem não comprovam que a conta foi paga.
4. **Como terminou o mês?** Abra **Relatórios → Fechamento do mês** e escolha o mês. Confira receitas, gastos, limites por categoria, aportes menos resgates e dívidas acompanhadas. O resultado do mês corrente vai só até hoje. Saldo atual não vale como saldo histórico de dívida ou cofrinho; dado indisponível não vira zero. **Abrir orçamento do próximo mês** leva ao mês seguinte ao selecionado; **Abrir calendário atual de contas** mostra o calendário atual. Essa revisão não bloqueia o mês, quita contas nem lança ajustes.
5. **Quero um Início mais simples.** Abra **Início → Personalizar início → Essencial** para focar no saldo, na previsão diária e nas ações. Em orçamento por envelopes, **Para Orçar** continua em primeiro. As outras telas continuam disponíveis. Escolher **Completo** recupera a organização anterior; quem não muda a opção continua no modo Completo.

### Recursos de uso diário que continuam disponíveis

- **Quanto posso gastar hoje?** No **Início**, abra **Ver cálculo** para ver o que já está reservado. Sem vencimento, o compromisso fica em um grupo próprio; não aparece como se vencesse no último dia do mês. Se faltar informação que possa mudar o resultado, inclusive o valor de um agendamento, a projeção fica em **Aguardando conferência**.
- **O que está pesando no mês?** No **Orçamento** de acompanhamento, filtre **Só categorias com limite** para ver primeiro as que precisam de atenção. Em **Lançamentos**, o filtro de categoria soma só a parte correspondente de uma compra dividida. Uma compra de R$ 100, com R$ 70 de mercado e R$ 30 de farmácia, soma R$ 30 no filtro de farmácia.
- **Que valor é esse no cartão?** Abra o cartão no painel do banco. No calendário de contas, **Sem fatura para esta data** não quer dizer “pago”: sem a fatura correspondente, o saldo atual do cartão não vira uma cobrança do mês. Um cofrinho com saldo parcial ou estimado pelo extrato também não equivale a um saldo confirmado pelo banco.
- **Preciso trazer um extrato ou uma cópia?** Na importação de lançamentos, revise as linhas e a conta de destino. Capturas de notificações feitas antes da 0.8.0 sem identificação do orçamento exigem revisão: não entram automaticamente no orçamento aberto. Em **Backups**, **Importar** adiciona um ZIP compatível à lista sem restaurar o orçamento. A cópia importada também pode ser espelhada em uma pasta ou enviada ao Google Drive/WebDAV, conforme os destinos de backup configurados; confira-os antes de importar dados privados. **Restaurar** substitui o orçamento aberto, sem mesclar lançamentos. A restauração preserva a identidade da conexão atual, rejeita um vínculo de nuvem explicitamente diferente e reinicia o estado de sincronização. **Exportar** gera um ZIP com dados financeiros sem senha: guarde-o em local privado.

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

## Conectar seu banco: um ou dois perfis do Pluggy

Para buscar dados bancários em um orçamento local, você precisa de uma aplicação no [Pluggy](https://dashboard.pluggy.ai), mas não de um servidor Actual nem de um computador ligado. **Use um perfil por aplicação Pluggy, não por banco.** Se Nubank e Itaú estiverem na mesma aplicação, basta um perfil com os dois Item IDs. Use dois perfis só se tiver dois pares diferentes de Client ID e Client Secret.

1. No painel do Pluggy, localize o **Client ID** e o **Client Secret** da aplicação. Conecte o banco pelo [Meu Pluggy](https://docs.pluggy.ai/pt/docs/guides/meu-pluggy-personal-use), autorize o que quer compartilhar no fluxo do banco e copie o **Item ID**. Não digite a senha do banco no Groschen.
2. No Groschen, abra **Contas → +** (ou **Conectar pelo Meu Pluggy** no primeiro uso). No **Perfil 1**, salve o par da aplicação e os Item IDs dela, separados por vírgulas. Ao atualizar da 0.6.0, as credenciais já salvas ficam no Perfil 1. Um vínculo antigo só volta a importar automaticamente se for possível identificar a aplicação de origem. Se um orçamento também usava servidor Actual e a origem estiver incerta, descubra a conta pelo perfil correto e vincule-a à **conta já existente**. Não crie uma cópia: os lançamentos antigos continuam lá.
3. Se tiver uma segunda aplicação, selecione **Perfil 2** e repita com **as credenciais e os Item IDs dessa aplicação**. Não repita o mesmo Client ID ou Item ID nos dois perfis. Trocar o perfil na tela apenas escolhe qual configuração editar. Os vínculos verificados acompanham a aplicação, mesmo que ela mude de perfil. Uma aplicação diferente não assume seus vínculos antigos.
4. Toque em **Descobrir contas** e confira o banco e o perfil antes de vincular cada conta ao orçamento. Para atualizar todas as contas vinculadas, puxe a lista de **Contas** para baixo. Se ativada, a atualização automática também usa os dois perfis. Uma renovação de consentimento ou falha em um perfil não exige remover o outro.

**Onde ficam os dados?** As credenciais são protegidas pelo Android Keystore e não entram no backup do orçamento. Remover um perfil no aparelho interrompe as importações desse perfil para todos os orçamentos locais que o usam; o outro perfil e os lançamentos já importados permanecem. Em outro aparelho, configure novamente os perfis para retomar as importações. O segundo perfil é um recurso do Groschen: suas contas vinculadas não são buscadas pelo servidor Actual nem com a chave do primeiro perfil. Esse modo local é destinado ao uso pessoal com suas próprias credenciais; não distribua um APK com chaves incorporadas. A [orientação de segurança da Pluggy](https://docs.pluggy.ai/pt/docs/security/credentials) recomenda manter segredos de aplicações de produção em um backend protegido. O modo separado com servidor Actual tem seu próprio fluxo de credenciais.

### O que aparece no Nubank e no Itaú

Abra a conta vinculada para ver o painel do banco. O conector, o tipo de conta e o consentimento determinam quais saldos, lançamentos, faturas e investimentos podem aparecer. Uma informação ausente é **desconhecida**, não zero. Um dado antigo, preservado da mesma conexão, não comprova que uma fatura já foi paga. Se faltar um dado, confira o que foi autorizado no Meu Pluggy antes de criar um ajuste manual.

- **Nubank:** o limite usado do cartão não é a fatura a pagar. Se o banco não enviar uma fatura com valor e vencimento, não use o limite usado como substituto. Um investimento identificado apenas como RDB ou CDB também não comprova que exista uma Caixinha específica com aquele saldo.
- **Itaú:** o saldo informado da conta já inclui o valor em aplicação automática. Por exemplo, R$ 1.000 de saldo com R$ 300 aplicados automaticamente continuam sendo R$ 1.000, não R$ 1.300. Se um investimento separado puder representar o mesmo valor, o painel sinaliza a dúvida em vez de somar duas vezes.

### Quanto posso gastar hoje?

O Início divide o dinheiro já disponível pelos dias restantes, depois de descontar compromissos em aberto e sua margem de segurança; uma receita futura ou um crédito bancário ainda pendente não aumenta a sugestão de hoje. Em **Ver cálculo**, você pode conferir os valores, corrigir datas ou remover previsões duplicadas.

**Mesmo valor e data próxima não comprovam pagamento.** Se um débito coincidir com um compromisso, abra o calendário e confira antes de associar. Uma coincidência exata e isolada continua **A conferir** e o compromisso continua reservado; se houver vários candidatos, a sugestão diária pode ficar suspensa. Desfazer a associação devolve a reserva sem apagar o lançamento do extrato. Para uma fatura informada pelo banco, um estorno, um crédito em outra fatura ou uma queda no saldo geral do cartão não quitam a fatura: é preciso pagamento atribuído àquela fatura ou uma associação que você confirmou.

### Atualizar a instalação da 0.8.0

Faça um backup em **Configurações → Backups**, exporte-o e guarde a cópia fora do aplicativo em local privado. Para atualizar sem apagar os dados, o APK da 0.9.0 (código 11) precisa ter o mesmo identificador e certificado da sua 0.8.0 (código 10). Instale **sobre** a versão existente. Se o Android recusar a assinatura ou tentar instalar um segundo aplicativo, pare: não desinstale nem limpe os dados da versão atual. O backup do orçamento não inclui as credenciais do Pluggy. Veja o [roteiro de conferência da 0.9.0](RELEASE_SMOKE_TEST.md#groschen-090-daily-routine). A compatibilidade com bancos reais depende do conector e do consentimento; não há homologação em aparelho físico nem em contas bancárias reais desta versão.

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
