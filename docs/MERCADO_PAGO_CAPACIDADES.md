# Mercado Pago: matriz de capacidades

Pesquisa de 2026-12-22, revista em 2026-12-23 em documentação oficial. "Confirmado" quer dizer que a documentação garante o recurso **para o
Mercado Pago**. "Documentado no Pluggy" quer dizer que o campo existe na API, sem garantia de que o conector do Mercado
Pago o preencha. **Visto em conta real** quer dizer que um diagnóstico anônimo da 0.4.0 trouxe o campo preenchido, sem mostrar valores. O roteiro está em
[MERCADO_PAGO_VALIDACAO.md](MERCADO_PAGO_VALIDACAO.md).

Conectores Open Finance do Pluggy: **606** (pessoa física) e **665** (empresas).

| Recurso | Fonte | Endpoint ou campo | Disponibilidade confirmada | Limitações | Estratégia alternativa | Validar em conta real |
|---|---|---|---|---|---|---|
| Saldo disponível | [Pluggy][contas] | `GET /accounts`, `balance` | Documentado no Pluggy | Em alguns bancos já inclui o auto-investido; Mercado Pago não é citado | Maior valor, marcado como estimado | Sim |
| Saldo bloqueado | [Pluggy][contas] | `bankData.closingBalance` menos `balance` | Documentado no Pluggy | Pode não vir | Não mostrar | Sim |
| Saldo em tempo real | [Pluggy][tempo] | `GET /accounts/{id}/balance` | Documentado para Open Finance | Cota de 420 por mês; só saldo, não movimentações | Usar o último saldo do Pluggy | Sim |
| Auto-investido ("rendendo") | [Pluggy][contas], [Open Finance Brasil][ofb] | `bankData.automaticallyInvestedBalance` | **Visto em conta real**, igual ao saldo | Igual não se soma; se divergir, a relação não está escrita | O usuário confirma o total | Só se divergir |
| Cofrinhos como investimento | [Cobertura][cobertura] | `GET /investments` | **Vazio em conta real** com cofrinhos | Serve a CDB e fundos contratados à parte | Saldo reservado | Não |
| Cofrinhos como saldo reservado | [Pluggy][contas], [2.5.0-beta][ofb25] | `bankData.reservedBalances[]` | **Visto em conta real**: um registro por cofrinho, com nome e identificador | O rascunho diz que o saldo disponível não inclui a reserva; nada confirma para o Mercado Pago | Mostrar separado até o usuário confirmar | **Sim, prioridade**: valores e relação com o saldo |
| Movimentação de cofrinho | [2.5.0-beta][ofb25] | `operationType` `TRANSFERENCIA_SALDO_RESERVADO` | Só no rascunho do Open Finance | Provável origem dos tipos desconhecidos da 0.4.0 | Resgates e palavras do extrato | Sim |
| Taxa do cofrinho | [Pluggy][contas] | `reservedBalances[].availableAmounts[].remuneration`; `rate`, `rateType` | Documentado no Pluggy | Pode não vir | Não mostrar | Sim |
| Movimentações de investimento | [Pluggy][movinv] | `GET /investments/{id}/transactions` | Documentado no Pluggy | Cobertura varia por produto | Extrato da conta | Sim |
| Rendimentos | [Pluggy][movinv] | Tipo `INTEREST`; `operationType` `RENDIMENTO_APLIC_FINANCEIRA` | Documentado no Pluggy | No Open Finance, `amountProfit` e `annualRate` vêm nulos | Estimar pelo crescimento do saldo | Sim |
| Movimentações da conta | [Pluggy][trans] | `GET /v2/transactions` | Documentado no Pluggy | Datas em UTC; `/transactions` acaba em 2026-12-31 | Não há | Sim |
| Identificador estável | [Pluggy][trans] | `providerId` | **Vazio em conta real** | Reconectar pode exigir casar por valor e data | Valor e data próximos | Não |
| Pix e contrapartes | [Pluggy][trans] | `operationType`, `paymentData.payer`, `paymentData.receiver` | **Visto em conta real** na maioria das linhas | `merchant`, `providerId` e `providerCode` vieram vazios; falta saber se vem documento | Texto da descrição | Sim |
| Categoria e estabelecimento | [Pluggy][cat] | `category`, `merchant` | Só com o plano Pro do Pluggy | Podem vir vazios no Meu Pluggy | Mapa por tipo de operação | Sim |
| Cartão e limites | [Pluggy][contas] | `creditData.creditLimit`, `availableCreditLimit` | **Vazio em conta real**; pode não ser compartilhado | `balance` é o limite usado, com parcelas futuras | Explicar a ausência | Sim |
| Fatura fechada | [Pluggy][faturas] | `GET /bills` | Documentado para Open Finance | Cota de 30 por mês | Não mostrar | Sim |
| Fatura aberta | [Pluggy][ciclo] | Não há | **Não existe** | `balanceCloseDate` vem nulo | Soma das compras pendentes | Sim |
| Pagamento da fatura | [Pluggy][faturas] | `bills[].payments[]` | Documentado no Pluggy | O pagamento aparece na fatura seguinte | "Pagamento não informado" até lá | Sim |
| Parcelamentos | [Pluggy][parcelas] | `creditCardMetadata.installmentNumber`, `totalInstallments` | Documentado no Pluggy | Sem identificador do grupo; `totalAmount` não vem no Open Finance | Agrupar por texto, valor e número | Sim |
| Empréstimos | [Pluggy][emprestimos] | `GET /loans` | **Visto em conta real**: tipo, datas, valor, `installments`, `payments` | Sem cronograma regular nem renegociação | [CREDITO_MERCADO_PAGO.md](CREDITO_MERCADO_PAGO.md) | Sim |
| Mercado Livre | Extrato | Descrição | Não confirmado | Sem número do pedido nem produto | Marcar quando o texto cita | Sim |
| Cashback e estornos | Extrato | Descrição; estorno sem ligação com a compra | Não confirmado | Não há campo próprio | Ligar só quando for a única opção; senão perguntar | Sim |
| Validade do consentimento | [Pluggy][consent] | `item.consentExpiresAt`, `GET /consents` | **Visto em conta real** como 9999-12-31 | Vencido, as listas vêm vazias | Data distante lida como prazo não informado | Não |
| Taxa CDI | [Banco Central][cdi] | SGS, série 12 | **Confirmado** | Só dias úteis | Sem projeção até a consulta funcionar | Não |

## API oficial do Mercado Pago

O [portal de desenvolvedores](https://www.mercadopago.com.br/developers/pt/reference) atende quem vende. Os relatórios de
dinheiro liberado (`/v1/account/release_report`) são de conta de vendedor. Não foi encontrada documentação de saldo,
cofrinhos, rendimentos ou cartão de uma conta pessoal. Por isso o Groschen não a usa. APIs privadas ou engenharia reversa
estão fora do projeto.

## Limites de uso

Gerais: 360 consultas por minuto. Open Finance, por mês e por conta: saldo 420, movimentações recentes 240,
investimento 120, faturas 30 e lista de investimentos 30 ([limites][limites]). Quem gasta essa cota é a atualização do
Pluggy no banco e o saldo em tempo real, não a leitura do que o Pluggy já guardou.

[contas]: https://docs.pluggy.ai/en/docs/products/accounts
[tempo]: https://docs.pluggy.ai/en/docs/products/real-time-balance
[trans]: https://docs.pluggy.ai/en/docs/products/transactions
[cat]: https://docs.pluggy.ai/en/docs/products/transaction-categorization
[movinv]: https://docs.pluggy.ai/en/docs/products/investment-transactions
[cobertura]: https://docs.pluggy.ai/docs/investments-open-finance-coverage
[faturas]: https://docs.pluggy.ai/en/docs/products/credit-card-bills
[ciclo]: https://docs.pluggy.ai/en/docs/products/credit-card-statement-cycle
[parcelas]: https://docs.pluggy.ai/en/docs/products/credit-card-installments
[emprestimos]: https://docs.pluggy.ai/en/docs/products/loans
[consent]: https://docs.pluggy.ai/en/docs/connections/consents
[limites]: https://docs.pluggy.ai/en/docs/open-finance/rate-limits
[ofb]: https://raw.githubusercontent.com/OpenBanking-Brasil/openapi/main/swagger-apis/accounts/2.4.2.yml
[ofb25]: https://raw.githubusercontent.com/OpenBanking-Brasil/openapi/main/swagger-apis/accounts/2.5.0-beta.2.yml
[cdi]: https://api.bcb.gov.br/dados/serie/bcdata.sgs.12/dados/ultimos/1?formato=json
