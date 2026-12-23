# Cofrinhos do Mercado Pago

Desde a 0.4.1 o Groschen lê cada cofrinho por `bankData.reservedBalances`. Um diagnóstico real da 0.4.0 trouxe por esse
campo exatamente a quantidade de cofrinhos que a conta tinha no app oficial, enquanto `/investments` veio vazio. Nomes e
valores ainda precisam ser conferidos: veja [MERCADO_PAGO_VALIDACAO.md](MERCADO_PAGO_VALIDACAO.md).

## O que as fontes dizem

Pluggy: [contas](https://docs.pluggy.ai/en/docs/products/accounts), referência da API e SDK oficial. Open Finance Brasil:
[accounts 2.5.0-beta.2](https://raw.githubusercontent.com/OpenBanking-Brasil/openapi/main/swagger-apis/accounts/2.5.0-beta.2.yml), que ainda é rascunho.

| Pergunta | Resposta da documentação | O que o Groschen faz |
|---|---|---|
| O que é a reserva | "Saldos reservados em produtos caixinhas/reserva", não ligados a investimentos. O Pluggy cita também bloqueio judicial | Trata como cofrinho; você pode marcar "Não é um cofrinho" |
| Identificador | `identification`: identificador único (UUID no Open Finance) | É a chave, junto com a conta. O nome nunca é |
| Nome | `name`: dado pelo usuário, pode faltar | Mostra; mudança vira registro, não outro cofrinho |
| Valor | `availableAmounts[].amount`, em unidade monetária, uma entrada por faixa de remuneração | Converte para centavos e soma as faixas |
| Moeda | `availableAmounts[].currencyCode` | Outra moeda não é somada; o valor fica como desconhecido |
| Taxa | `remuneration`, frações (1,1 = 110%) | Mostra a primeira faixa |
| Datas | Nenhum campo | Usa a data da última atualização do banco |
| Relação com o saldo | O rascunho diz que o saldo disponível "não considera [...] reserva de saldo". Nada confirma isso para o Mercado Pago | Pergunta a você |

## Identidade

Chave: `reserved:<conta>:<identification>`. Duas reservas com o mesmo nome continuam separadas. Sem identificador, a chave
vem do nome e fica marcada como provisória. Se o banco trocar o identificador, abra o cofrinho novo e use
**É continuação de outro cofrinho**: histórico, meta e aparência são reunidos, e dá para desfazer.

Um cofrinho só é dado como **fora da lista** quando o banco respondeu por completo: conta atualizada e lista recebida, ou
aviso de que não há reservas. Falha, dado antigo ou "tem reservas" sem a lista não mudam nada. Ele nunca é apagado.

## Histórico

Cada sincronização bem-sucedida guarda o saldo **quando ele muda**, no máximo um por dia: hora da leitura, data do banco,
centavos, moeda, origem e se havia identificador.

- **Onde:** linhas `groschen-cofrinho-history-<chave>@<AAAAMM>` da tabela `preferences`, que o Actual ignora. Nenhuma tabela
  foi criada. Por isso o histórico segue o backup do orçamento e a sincronização, e não se perde ao trocar de aparelho.
- **Tamanho:** cerca de 40 bytes por dia com mudança. Nada expira.
- **Limite:** dois aparelhos sincronizados que gravem o mesmo mês antes de trocar dados ficam com a versão mais recente do mês.
- **Antes da primeira leitura:** nada é desenhado, a não ser o que as movimentações que você associou permitem calcular. Essa
  parte aparece mais clara e identificada como estimada.

## Movimentações

São candidatas as de tipo `TRANSFERENCIA_SALDO_RESERVADO`, `RESGATE_APLIC_FINANCEIRA`, `OUTROS` com `APLIC_FINANCEIRA`, e as que
batem com as palavras da conta. Nenhuma entra em um cofrinho do banco sozinha.

O Groschen **sugere** a ligação em dois casos, e você aceita ou não:

1. a descrição cita o nome de um único cofrinho;
2. o saldo de um único cofrinho mudou nesse valor, no intervalo entre duas leituras, sem outra movimentação que sirva.

O que o saldo mudou e nenhuma movimentação explica aparece como **Variação sem movimentação**. Só um ganho de até 0,1% ao dia,
sem linha duvidosa por perto, é mostrado como rendimento estimado. Ele nunca vira lançamento.

## Patrimônio

| Resposta | Total |
|---|---|
| Já estão incluídos no saldo | saldo |
| São adicionais ao saldo | saldo + cofrinhos |
| Ainda não sei | nenhum total; os valores aparecem separados |

A resposta é por conta (`groschen-reserved-relation-<conta>`) e pode ser revista. Também não há total quando um cofrinho vem sem
valor, quando o saldo e o dinheiro rendendo divergem sem explicação, ou quando os cofrinhos somam mais que o saldo que os
conteria.

## Prioridade das fontes

Sua resposta, saldo reservado, investimento vinculado, tipo informado pelo banco, palavras do extrato. Um cofrinho que apareça
como reserva e como investimento, com mesmo nome e valor, é contado uma vez.
