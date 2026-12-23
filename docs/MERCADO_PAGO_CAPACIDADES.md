# Mercado Pago: matriz de capacidades

Pesquisa de 2026-12-22 em documentação oficial. "Confirmado" quer dizer que a documentação garante o recurso **para o
Mercado Pago**. "Documentado no Pluggy" quer dizer que o campo existe na API, sem garantia de que o conector do Mercado
Pago o preencha. Nenhuma linha foi testada com uma conta real; o roteiro está em
[MERCADO_PAGO_VALIDACAO.md](MERCADO_PAGO_VALIDACAO.md).

Conectores Open Finance do Pluggy: **606** (pessoa física) e **665** (empresas).

| Recurso | Fonte | Endpoint ou campo | Disponibilidade confirmada | Limitações | Estratégia alternativa | Validar em conta real |
|---|---|---|---|---|---|---|
| Saldo disponível | [Pluggy][contas] | `GET /accounts`, `balance` | Documentado no Pluggy | Em alguns bancos já inclui o auto-investido; Mercado Pago não é citado | Maior valor, marcado como estimado | Sim |
| Saldo bloqueado | [Pluggy][contas] | `bankData.closingBalance` menos `balance` | Documentado no Pluggy | Pode não vir | Não mostrar | Sim |
| Saldo em tempo real | [Pluggy][tempo] | `GET /accounts/{id}/balance` | Documentado para Open Finance | Cota de 420 por mês; só saldo, não movimentações | Usar o último saldo do Pluggy | Sim |
| Auto-investido ("rendendo") | [Pluggy][contas], [Open Finance Brasil][ofb] | `bankData.automaticallyInvestedBalance` | Documentado no Pluggy | A relação com `balance` não está escrita para o Mercado Pago | O usuário confirma o total | **Sim, prioridade** |
| Cofrinhos como investimento | [Cobertura][cobertura] | `GET /investments` | **Confirmado** para CDB e fundos no 606; no 665 só CDB e fundo de ações | A documentação cita Nubank e PicPay para "caixinhas", não o Mercado Pago | Saldo reservado; cofrinho do extrato | **Sim, prioridade** |
| Cofrinhos como saldo reservado | [Pluggy][contas] | `bankData.hasReservedBalance`, `reservedBalances[]` | Documentado no Pluggy | Não diz se está dentro de `balance` | Mostrar sem somar | Sim |
| Taxa do cofrinho | [Pluggy][contas] | `reservedBalances[].availableAmounts[].remuneration`; `rate`, `rateType` | Documentado no Pluggy | Pode não vir | Não mostrar | Sim |
| Movimentações de investimento | [Pluggy][movinv] | `GET /investments/{id}/transactions` | Documentado no Pluggy | Cobertura varia por produto | Extrato da conta | Sim |
| Rendimentos | [Pluggy][movinv] | Tipo `INTEREST`; `operationType` `RENDIMENTO_APLIC_FINANCEIRA` | Documentado no Pluggy | No Open Finance, `amountProfit` e `annualRate` vêm nulos | Estimar pelo crescimento do saldo | Sim |
| Movimentações da conta | [Pluggy][trans] | `GET /v2/transactions` | Documentado no Pluggy | Datas em UTC; `/transactions` acaba em 2026-12-31 | Não há | Sim |
| Identificador estável | [Pluggy][trans] | `providerId` | Documentado para Open Finance | Pode mudar quando a compra é lançada | Valor e data próximos | Sim |
| Pix e contrapartes | [Pluggy][trans] | `operationType`, `paymentData.payer`, `paymentData.receiver` | Documentado no Pluggy | Nome e documento podem faltar ou vir mascarados | Texto da descrição | Sim |
| Categoria e estabelecimento | [Pluggy][cat] | `category`, `merchant` | Só com o plano Pro do Pluggy | Podem vir vazios no Meu Pluggy | Mapa por tipo de operação | Sim |
| Cartão e limites | [Pluggy][contas] | `creditData.creditLimit`, `availableCreditLimit` | Documentado no Pluggy | `balance` é o limite usado, com parcelas futuras | Limite informado pelo usuário | Sim |
| Fatura fechada | [Pluggy][faturas] | `GET /bills` | Documentado para Open Finance | Cota de 30 por mês | Não mostrar | Sim |
| Fatura aberta | [Pluggy][ciclo] | Não há | **Não existe** | `balanceCloseDate` vem nulo | Soma das compras pendentes | Sim |
| Pagamento da fatura | [Pluggy][faturas] | `bills[].payments[]` | Documentado no Pluggy | O pagamento aparece na fatura seguinte | "Pagamento não informado" até lá | Sim |
| Parcelamentos | [Pluggy][parcelas] | `creditCardMetadata.installmentNumber`, `totalInstallments` | Documentado no Pluggy | Sem identificador do grupo; `totalAmount` não vem no Open Finance | Agrupar por texto, valor e número | Sim |
| Mercado Crédito | [Pluggy][emprestimos] | `GET /loans` | Documentado no Pluggy, sem confirmação para o Mercado Pago | Só empréstimos já contratados | Reconhecer a parcela pelo extrato | Sim |
| Mercado Livre | Extrato | Descrição | Não confirmado | Sem número do pedido nem produto | Marcar quando o texto cita | Sim |
| Cashback e estornos | Extrato | Descrição; estorno sem ligação com a compra | Não confirmado | Não há campo próprio | Ligar só quando for a única opção; senão perguntar | Sim |
| Validade do consentimento | [Pluggy][consent] | `item.consentExpiresAt`, `GET /consents` | Documentado no Pluggy | Vencido, as listas vêm vazias | Tratar como consentimento expirado | Sim |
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
[cdi]: https://api.bcb.gov.br/dados/serie/bcdata.sgs.12/dados/ultimos/1?formato=json
