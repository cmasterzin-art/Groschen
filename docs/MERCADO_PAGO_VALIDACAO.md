# Mercado Pago: validação com conta real

O desenvolvimento usou só dados sintéticos. A forma dos campos foi vista em um diagnóstico anônimo real; os valores, não. Faça um backup do
orçamento antes. Não coloque valores, nomes ou capturas reais no repositório.

## Preparo

1. Instale o APK de debug. Ele fica ao lado da versão de release como "Groschen Debug" e tem dados próprios.
2. Conecte o Mercado Pago no Meu Pluggy, salve as credenciais no Groschen, descubra e vincule a conta, os cofrinhos e o
   cartão que aparecerem.
3. Sincronize e abra o **Diagnóstico da conexão**. Toque em **Verificar agora** e em **Salvar arquivo**. O arquivo é
   anônimo e responde boa parte da lista abaixo.

## Conferir

| # | O que comparar com o app do Mercado Pago | Onde no Groschen | Se for diferente |
|---|---|---|---|
| 1 | Saldo total | Resumo → Confirmar o saldo | Escolha o total igual ao do app. Anote se o rendendo estava dentro ou fora do disponível |
| 2 | Cada cofrinho: quantidade, nome e saldo | Cofrinhos | Devem ser os mesmos do app. Se faltar valor, anote e gere um diagnóstico |
| 3 | O total do app com e sem os cofrinhos | Resumo → Conferir o patrimônio | Escolha a resposta cujo total é igual ao do app. Se nenhum for, deixe "Ainda não sei" |
| 4 | Guardar R$ 1 e retirar R$ 1 de um cofrinho | Extrato, no dia seguinte | Confira o tipo, a transferência e se não houve duplicação |
| 5 | Rendimento de um dia | Cofrinhos → Rendimentos | Veja se vem como confirmado, por cofrinho ou só na conta |
| 6 | Pix enviado, recebido e por QR | Extrato → detalhe | Confira o tipo, a contraparte e "Tipo informado pelo banco" |
| 7 | Dois Pix iguais no mesmo dia | Extrato | Os dois devem existir, também depois de sincronizar de novo |
| 8 | Limite total, usado e disponível | Crédito | Confirme que o usado inclui parcelas futuras |
| 9 | Fatura aberta e última fechada | Crédito | A aberta soma as compras pendentes; confira a diferença |
| 10 | Uma compra parcelada | Crédito → Parcelamentos | Confira a parcela atual e o que falta. Repita quando a próxima chegar |
| 11 | Pagamento da fatura | Extrato e Cartão | Deve virar transferência, sem contar como gasto duas vezes |
| 12 | Um estorno e um cashback | Extrato | Confira o tipo e a compra ligada |
| 13 | Compra pendente que foi lançada | Extrato | Deve continuar uma só |
| 14 | Compra feita depois das 21h | Extrato | Pode aparecer no dia seguinte por causa do UTC |
| 15 | Contratos de crédito: quantos ativos, dívida e próxima parcela | Crédito | A dívida deve ser a de quitação hoje, não o valor contratado |
| 16 | Duas pessoas do Pix, enviado e recebido | Extrato → Pessoas e empresas no Pix | Se tudo cair em "Sem identificação", o banco não manda documento |
| 17 | Renomear um cofrinho no app do banco | O mesmo cofrinho, no dia seguinte | Deve mudar o nome e manter o histórico |

## Sincronização

1. Sincronize três vezes seguidas: a segunda e a terceira devem mostrar zero novas.
2. Sincronize sem internet: aparece o erro e os dados anteriores ficam.
3. Compare a data dos dados do banco antes e depois de atualizar.
4. Quando a autorização vencer, o estado deve ser "Consentimento expirado", nunca uma lista vazia.

## Novo diagnóstico

Gere outro arquivo na 0.4.1 e compare com o da 0.4.0. Interessam: `reserves.recognized`, `balanceShape`, `operationTypes` e
`unknownOperations` (de onde vinham os 63), `loans.status` e `pix.identified`.

## Vindo da 0.3

1. Anote o saldo de cada conta antes de atualizar o app.
2. Abra a 0.4 e confira que os saldos do Groschen não mudaram.
3. Sincronize. Se surgir uma diferença igual ao valor rendendo, confirme o saldo (linha 1) antes de criar um ajuste.

## Testes instrumentados

Precisam de um aparelho ou emulador e não foram executados na nuvem:

```sh
./gradlew connectedInstrumentedAndroidTest
```
