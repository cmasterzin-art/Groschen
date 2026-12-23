# Diagnóstico bancário, versão 2

`format: groschen-diagnostics`, `version: 2`. O app lê também arquivos da versão 1 (0.4.0) e compara os dois em
**Comparar com um arquivo salvo**. Campos desconhecidos são ignorados.

O arquivo continua montado só de nomes fixos no código (`BankDiagnosticsFields`), códigos, tipos JSON e contagens. Nenhum texto
recebido do Pluggy é copiado.

## O que é novo

| Campo | Conteúdo |
|---|---|
| `consentEnd` | `DATED`, `NOT_INFORMED` ou `NO_END_SENTINEL`. `daysToConsentEnd` só existe com uma data de verdade |
| `reserves` | quantidade, nomeadas, identificadas, `uniqueIds`, nomes repetidos, entradas de `availableAmounts` por reserva, tipos, presença de valor, moeda e remuneração, zeradas, negativas, reconhecidas e ignoradas com o motivo (`MISSING`, `OTHER_CURRENCY`) |
| `loans` | contratos por situação, com pagamentos, contagem de parcelas, parcelas datadas e cronograma projetável |
| `unknownOperations` | tipos fora da lista, como `T1`, `T2`..., com linhas, quantas são entradas e quantas têm informação adicional. A numeração vale só naquele arquivo |
| `readings` | como o Groschen classificou as movimentações |
| `pix` | linhas de Pix e quantas identificam a outra parte |
| `balanceShape` | ganhou `RESERVED_ZERO`, `RESERVED_EQUAL`, `RESERVED_ABOVE_BALANCE` e `RESERVED_BELOW_BALANCE` |

`dates` e `renegotiation` saem como `NOT_DOCUMENTED`: a API não tem esses campos.

## `daysToConsentEnd: 2912085`

Contado de 23/12/2026, o valor cai em 31/12/9999. É uma data usada para dizer "sem fim". O Pluggy documenta que o consentimento sem prazo vem sem
data. Datas a partir de 2100 passam a ser lidas como **Prazo de consentimento não informado**, nunca como expiradas.

## `UNLISTED: 63`

A lista da 0.4.0 seguia a especificação 2.4.2. A 2.5.0-beta acrescenta `TRANSFERENCIA_SALDO_RESERVADO`, dinheiro que entra ou sai de
cofrinhos. É a explicação mais provável dos 63, ainda não confirmada: um novo diagnóstico mostrará o nome se for esse, ou `T1`
se for outro.

## Nunca sai do aparelho

Credenciais, identificadores, nomes de pessoas e cofrinhos, valores, descrições, chaves Pix, CPF, CNPJ, e-mails, telefones, dados
de conta e datas de movimentações. `BankDiagnosticsTest` procura cada um deles no arquivo gerado a partir de dados sintéticos.
