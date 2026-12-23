# Classificação financeira

Regra única em `data/finance/MoneyFlow.kt` (`MoneyClassifier`, `MoneySummary`), usada por Início, Contas e Orçamento.
As telas só diferem no período e nas contas que olham. Nada é gravado: a classificação é uma leitura.

## Ordem de decisão

1. Saldo inicial da conta: fora de tudo.
2. Categoria escolhida: receita ou despesa. Vale mais que o tipo do banco.
3. Transferência vinculada: entre contas próprias.
4. O que o banco (ou o usuário, ao corrigir o tipo) diz: rendimento, aplicação, resgate, transferência do mesmo titular,
   estorno, tarifa e juros, empréstimo, salário.
5. Nada disso: **aguardando classificação**. O sinal do valor nunca decide sozinho.

Pagamento de fatura sem o cartão vinculado também aguarda, porque pode ser o único registro daquele gasto.
Movimentações de contas fora do orçamento não entram, exceto rendimento.

## Três perguntas diferentes

- **Resultado:** receitas + rendimentos − (despesas + tarifas e juros − estornos).
- **Fluxo de caixa:** tudo que entrou menos tudo que saiu = resultado + aguardando + empréstimos + transferências − guardado.
- **Patrimônio:** saldos, cofrinhos e dívidas em uma data (`NetWorth`, `HomeBank`). Não depende do mês.

Compras no cartão contam na data da compra. O valor gasto por categoria é o do próprio orçamento (regra do Actual).

## Relatórios

Os cartões de receita e despesa deixam de fora o que só mudou de lugar e não tem categoria. O restante segue o Actual,
que conta as movimentações sem categoria pelo sinal; por isso um cartão pode somar mais que o Início.
Patrimônio, previsões e resumos sem filtro usam todas as linhas.

## Rendimento enviado como resgate

O Mercado Pago pode enviar o rendimento diário de um cofrinho como `RESGATE_APLIC_FINANCEIRA` ou `TRANSFERENCIA_SALDO_RESERVADO`.
Ele só é lido como rendimento quando é uma entrada, a descrição fala em rendimento e nada nela fala em resgate ou retirada.
Com as duas palavras, continua como resgate e fica na lista para revisão.

## 219 registros e "200 novos"

O diagnóstico conta as linhas dos últimos 60 dias. O aviso da conta conta só as ainda não vistas e guarda no máximo 200 por
conta (`MAX_NEW_BANK_TRANSACTIONS_PER_ACCOUNT`); por isso parava em 200. A importação segue o cursor até o fim. Agora o aviso mostra "200+".
