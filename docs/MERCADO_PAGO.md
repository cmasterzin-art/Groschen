# Mercado Pago no Groschen

Desde a versão 0.4. Cofrinhos em [COFRINHOS_MERCADO_PAGO.md](COFRINHOS_MERCADO_PAGO.md), empréstimos em
[CREDITO_MERCADO_PAGO.md](CREDITO_MERCADO_PAGO.md), diagnóstico em [DIAGNOSTICO_V2.md](DIAGNOSTICO_V2.md). O que cada fonte oferece está em [MERCADO_PAGO_CAPACIDADES.md](MERCADO_PAGO_CAPACIDADES.md);
o roteiro para conferir com uma conta real está em [MERCADO_PAGO_VALIDACAO.md](MERCADO_PAGO_VALIDACAO.md).

O Groschen lê o Mercado Pago só pelo [Meu Pluggy](https://docs.pluggy.ai/en/docs/guides/meu-pluggy-personal-use), com as
suas credenciais, guardadas com o Android Keystore. Ele nunca movimenta dinheiro e nunca pede a senha do banco. Este
projeto não tem vínculo com o Mercado Pago.

## O painel

Tocar em uma conta vinculada do Mercado Pago abre o painel. **Abrir o extrato completo** leva ao registro de sempre, com
edição, busca e conciliação. Contas de outros bancos continuam abrindo direto no registro.

| Aba | O que mostra |
|---|---|
| Visão geral | saldo, disponível, rendendo, conta mais cofrinhos, mês, cofrinhos, fatura, últimas movimentações, diferença de saldo e sincronização |
| Extrato | movimentações por tipo (Pix, transferências, compras, estornos etc.), detalhes e estornos a conferir |
| Cofrinhos | cada cofrinho com meta, histórico e evolução; movimentações sem cofrinho; palavras de reconhecimento |
| Rendimentos | dia, 7 dias, mês, mês passado, ano, total, histórico, por conta e cofrinho; projeção pelo CDI |
| Crédito | contratos, saldo devedor, parcelas e pagamentos |
| Cartão | limites, fatura aberta e fechadas, parcelamentos e pagamentos; sem cartão, explica o que a conexão disse |

### De onde vem cada valor

| Etiqueta | Significado |
|---|---|
| Confirmado | o banco informou o valor e a leitura dele não deixa dúvida |
| Confirmado por você | você comparou com o app do banco e escolheu a leitura |
| Estimado | o banco mandou valores ambíguos, ou o rendimento foi deduzido do crescimento do saldo |
| Pelo extrato | soma das movimentações reconhecidas; não é saldo do banco |
| Projetado | simulação; nunca entra no orçamento |

## Saldo disponível e dinheiro rendendo

Até a 0.3 o Groschen somava `balance` e `automaticallyInvestedBalance`. A documentação não autoriza essa soma. O Pluggy
lista bancos em que o primeiro valor já inclui o segundo, e o Open Finance Brasil define o segundo como o disponível
**mais** o aplicado. Somar contava o mesmo dinheiro duas vezes. Sobre o Mercado Pago, nenhuma das fontes diz nada.

A partir da 0.4 o total é o **maior** dos dois valores, marcado como Estimado, até você tocar em **Confirmar o saldo** e
escolher o total que o app do Mercado Pago mostra.

**Quem vem da 0.3** pode ver uma diferença igual ao valor rendendo, causada por um ajuste ou saldo inicial gravado com a
soma antiga. O painel explica essa causa. Nada é alterado sozinho: confirme primeiro o saldo e, se ainda houver
diferença, revise as movimentações ou crie o ajuste, que pede confirmação com o valor exato.

Os cofrinhos só entram no patrimônio depois que você diz, em **Conferir o patrimônio**, se já estão no saldo.

## Cofrinhos

A identificação usa a fonte mais confiável que existir, nesta ordem:

1. saldo reservado (`reservedBalances`), um por cofrinho;
2. investimento vinculado;
3. movimentação que você associou a um cofrinho;
4. texto do extrato, pelas palavras de reconhecimento.

Se o banco não listar os cofrinhos, crie um em **Novo cofrinho**, informe o saldo inicial e associe as movimentações.
**Fazer o mesmo com descrições iguais** associa também as próximas. Cada conta pode ter palavras que incluem e que excluem, com
prévia do resultado. Uma transferência já ligada a um cofrinho listado não conta de novo em um cofrinho do extrato.

Nome, ícone, cor e meta podem ser mudados em qualquer cofrinho.

## Rendimentos

- **Confirmado**: movimentação de rendimento que o banco mandou.
- **Estimado**: o saldo de um cofrinho listado cresceu pouco (até 0,1% por dia) sem movimentação. Quando o rendimento
  confirmado do período chega, a estimativa sai e fica só um registro.
- Uma sincronização incompleta não gera estimativa.
- **Projeção pelo CDI**: você informa o percentual e os dias úteis e busca a taxa na série 12 do
  [Banco Central](https://api.bcb.gov.br/dados/serie/bcdata.sgs.12/dados/ultimos/1?formato=json), só quando toca no
  botão. O resultado mostra bruto, imposto e líquido, com as premissas. Os dias corridos do imposto são aproximados
  a partir dos dias úteis, e o IOF dos primeiros 29 dias não entra.

## Extrato, estornos e categorias

O tipo de cada movimentação vem primeiro dos campos do banco (`operationType`, dados do Pix, parcela) e só depois do
texto. O detalhe diz qual foi a origem e sempre guarda a descrição original. CPF e CNPJ aparecem mascarados.

- **Pessoas e empresas no Pix** agrupa por documento ou conta, nunca só pelo nome. Quem não tem nenhum dos dois fica em **Sem
  identificação**. O app usa um resumo do documento só na memória e mostra o CPF mascarado.
- **Mudar o tipo**, no detalhe, corrige a classificação (`groschen-operation-<transação>`) e pode ser desfeito.
- **Transferência própria** só é reconhecida quando o banco manda o documento completo dos dois lados e eles são iguais.
- **Pagamento de fatura** e transferência própria viram transferência quando os dois lados aparecem em contas
  vinculadas, com o mesmo valor, em até 3 dias e sem outra opção possível.
- **Estorno** é ligado à compra só quando há uma única compra igual, do mesmo valor, na mesma conta, em até 180 dias e
  com o mesmo estabelecimento. Os outros casos ficam em **Estornos para conferir**.
- **Mercado Livre, Meli+ e Mercado Crédito** são marcados quando a descrição os cita. O banco não informa o produto
  comprado, e o Groschen não inventa um.

Ordem das categorias: a que você escolheu, suas regras, o mapa de categorias do Pluggy e, por último, o tipo da operação
(em **Ajustes → Categorias do banco**). Nenhuma categoria existente é trocada.

## Cartão

- O banco informa o **limite usado**, que inclui parcelas futuras. Por isso o Groschen não oferece igualar o cartão a
  esse valor.
- A **fatura aberta** é a soma das compras pendentes, porque o Open Finance não entrega a fatura antes do fechamento.
- Uma fatura só aparece como paga quando a seguinte fecha e traz o pagamento.
- Compras de 12x são agrupadas pela descrição, pelo valor e pelo número da parcela, pois não há identificador do
  parcelamento. As parcelas futuras são calculadas na hora e nunca gravadas: quando a real chega, a projetada some.
- Duas compras iguais no mesmo cartão podem ser confundidas. Nesse caso o painel avisa.

## Sincronização

O Meu Pluggy consulta o banco cerca de uma vez por dia. O Groschen lê o que o Pluggy já tem, e por isso mostra duas
datas: a dos dados do banco e a da leitura. O botão de atualizar pede também o saldo em tempo real quando o banco
permite; as movimentações continuam sendo as da última atualização do Pluggy.

- Atualização automática: desligada, 6, 12 ou 24 horas (no diagnóstico).
- Erros passageiros e limite de consultas são repetidos com espera crescente. Uma falha mantém os dados anteriores.
- As últimas 20 sincronizações ficam no aparelho, com novas, atualizadas, conciliadas e erros por conta.
- Uma linha que o banco deixou de enviar é apontada como possível causa de diferença e nunca apagada.

## Diagnóstico da conexão

Abre pelo ícone no painel ou em **Sincronização bancária → Diagnóstico da conexão**. Só faz leituras e mostra o estado de cada recurso:
Disponível, Indisponível, Não informado, Sem movimentações, Erro na consulta, Consentimento expirado, Dados
desatualizados ou Aguardando validação.

**Salvar arquivo** grava um JSON com nomes de campos, tipos, presença e contagens. O arquivo é montado a partir de uma
lista fechada de campos (`BankDiagnosticsFields`), nunca da resposta do Pluggy. Não contém credenciais, identificadores,
nomes, documentos, descrições, valores nem datas de movimentações. Você escolhe onde salvar; nada é enviado.

## Onde cada informação fica

| Dado | Onde | Backup do orçamento e sincronização Actual |
|---|---|---|
| Cofrinho: nome, ícone, cor, meta, saldo inicial, descrições lembradas | preferência `groschen-cofrinho-pot-<chave>` | sim |
| Palavras por conta | `groschen-cofrinho-rules-<conta>` | sim |
| Associação de uma movimentação | `groschen-cofrinho-row-<transação>` | sim |
| Resposta sobre um estorno | `groschen-refund-<transação>` | sim |
| Histórico e nome de cada cofrinho | `groschen-cofrinho-history-*`, `groschen-cofrinho-seen-*` | sim |
| Relação entre saldo e cofrinhos | `groschen-reserved-relation-<conta>` | sim |
| Tipo corrigido, pagamento de contrato, ordem dos cofrinhos | `groschen-operation-*`, `groschen-loan-payment-*`, `groschen-cofrinho-sort` | sim |
| Relação entre saldo e rendendo | `groschen-invested-relation-<conta>` | sim |
| Categorias por tipo de operação | `groschen-bank-category-map`, chaves `op:<TIPO>` | sim |
| Última resposta do banco por conta | arquivo `groschen_bank_snapshots` | não, só no aparelho |
| Histórico de sincronizações | arquivo `groschen_sync_history` | não, só no aparelho |
| Intervalo automático | `groschen_automatic_sync` | no backup de ajustes |

As preferências usam a tabela `preferences` do Actual, que ignora chaves desconhecidas. O esquema do banco não mudou, e
por isso não há migração. Depois de restaurar um backup em outro aparelho, sincronize uma vez para refazer o que é local.

## Decisões de arquitetura

- **Camada de instituições** (`data/bank/institution`): tudo o que é próprio de um banco está em `Institutions`. As telas
  recebem um `BankPanel` pronto e não comparam nomes de bancos. Um banco novo ganha uma entrada em `Institutions`,
  `hasPanel = true` e, se precisar, um `StatementHints` com o texto do extrato dele.
- **Cálculo em leitura**: classificação, parcelamentos, estornos e rendimentos são funções puras sobre as transações e o
  `raw_synced_data`. Uma melhoria vale para o histórico inteiro sem regravar nada.
- **Identificador do banco** (`providerId`): separa duas compras iguais no mesmo dia e reconhece a mesma compra depois
  de reconectar. Uma compra pendente pode receber o identificador definitivo ao ser lançada.
- **Só o Pluggy**: a API oficial do Mercado Pago é voltada a vendedores. Veja a matriz de capacidades.

## Limitações conhecidas

- O Pluggy manda datas em UTC. Uma movimentação feita à noite pode aparecer no dia seguinte.
- Depois que o consentimento vence, o Pluggy devolve listas vazias. O Groschen trata isso como consentimento expirado.
- Resgates, cofrinhos e cashback dependem do texto quando o banco não manda o campo próprio, e o texto pode mudar.
