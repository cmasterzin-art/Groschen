# Crédito e empréstimos

A aba **Crédito** do painel mostra os contratos que a conexão envia em `GET /loans`. Fontes:
[Pluggy](https://docs.pluggy.ai/en/docs/products/loans) e [Open Finance Brasil, loans 2.5.0](https://raw.githubusercontent.com/OpenBanking-Brasil/openapi/main/swagger-apis/loans/2.5.0.yml). O Groschen
não faz nenhuma operação bancária e não cria lançamentos a partir de contratos.

## Como cada campo é lido

| Dado | Campo | Cuidado |
|---|---|---|
| Valor contratado | `contractAmount` | Nunca é tratado como dívida |
| Saldo devedor | `payments.contractOutstandingBalance` | "Valor necessário para liquidar a dívida" hoje |
| Pagas, a vencer, vencidas | `installments.paidInstallments`, `dueInstallments`, `pastDueInstallments` | O total de parcelas só aparece com os três |
| Prazo | `totalNumberOfInstallments` + `typeNumberOfInstallments` | É um prazo em dias, meses ou anos, não uma contagem de parcelas |
| Parcelas com data e valor | `installments.balloonPayments` | Só as irregulares; o cronograma regular não é enviado |
| Pagamentos | `payments.releases[]` | `isOverParcelPayment` marca pagamento antecipado ou avulso |
| CET e juros | `CET`, `interestRates[]` | Frações: 0,29 = 29% |
| Renegociação | Não há campo | Não é mostrada |

## Situação

- **Encerrado:** data de liquidação passada, saldo devedor zerado, ou todas as parcelas pagas, sem sinal contrário.
- **Ativo:** saldo devedor maior que zero ou parcelas a vencer, sem sinal contrário.
- **Desconhecida:** faltam dados ou eles se contradizem, como contrato liquidado com dívida.

O produto só é chamado de Mercado Crédito quando o próprio nome do contrato diz isso.

## Estimativas

- **Valor da parcela:** só quando as duas últimas regulares pagas foram iguais. Partes da mesma parcela são somadas.
- **Datas futuras:** partem do primeiro vencimento e da periodicidade e são marcadas como projetadas. Se caírem no passado ou
  depois do fim do contrato, nenhuma é mostrada.
- **Por mês:** soma das parcelas estimadas dos contratos mensais.

## Ligação com o extrato

Um pagamento é ligado sozinho a uma saída quando ela é a única com o mesmo valor em até 3 dias e o banco ou o texto indica
crédito. Nos outros casos você escolhe. A ligação só informa (`groschen-loan-payment-<pagamento>`) e não muda lançamentos.

## Tela inicial

As dívidas entram no patrimônio líquido só pelo saldo devedor informado. Não há total se algum contrato não tiver situação ou dívida
conhecida, ou se você já mantiver uma conta de dívida, que poderia contar o mesmo valor duas vezes.
