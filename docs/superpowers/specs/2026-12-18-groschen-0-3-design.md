# Groschen 0.3.0 — categorias automáticas do banco e tela de cofrinhos

Data: 2026-12-18. Branch: `versao-0-3`.

## Intenção

Na 0.2.0 o saldo do Mercado Pago passou a aparecer. Faltam duas coisas:

1. Não dá para ver os cofrinhos: nem o saldo, nem quanto entrou, nem quanto saiu.
2. As transações do Mercado Pago chegam sem categoria.

A 0.3.0 resolve as duas sem servidor e sem mudar o formato do orçamento do Actual.

Não se sabe ainda se o conector do Mercado Pago no Meu Pluggy lista cofrinhos como investimentos. O
design cobre os dois casos. Quando o Pluggy lista um cofrinho, os dados vêm de lá. Quando não lista,
as movimentações são reconhecidas no extrato da conta.

## O que existe hoje

- O Pluggy manda em cada transação a categoria dele: `categoryId` (texto numérico, por exemplo
  `05070000`) e `category` (nome em inglês, por exemplo "Transfer - PIX"). O `PluggyFeed` achata a
  transação inteira para `raw_synced_data`, então esses dois campos já ficam gravados em cada linha
  importada, inclusive nas antigas. O caminho pelo servidor Actual também grava o JSON achatado.
- Na importação, as regras do orçamento rodam em todas as linhas baixadas (`ImportRules`). O
  aprendizado de categorias (`CategoryLearning`) só cria regras depois que o usuário categoriza à
  mão. Conta nova chega toda sem categoria.
- Cofrinhos listados pelo Pluggy viram contas com `account_id` `investment:<id>` (0.2.0). O Início
  mostra um bloco "Cofrinhos", mas só quando há uma conta dessas.
- Preferências sincronizadas: `ActualEntityWriter.setPreference(id, value)` e
  `ActualBudgetDatabase.fetchPreferences(ids)`. O Actual ignora chaves que não conhece.

## Objetivos

1. **Categorias do banco.** Cada categoria do Pluggy que já apareceu pode ser ligada a uma categoria
   do orçamento, uma vez. Depois disso, toda transação nova sem categoria recebe a escolhida. Um
   botão aplica a mesma ligação às transações antigas que ainda estão sem categoria.
2. **Tela Cofrinhos.** Um cartão por cofrinho, com saldo e, no mês selecionado, quanto entrou,
   saiu e rendeu. Tocar no cartão abre as movimentações.
3. **Cofrinhos pelo extrato.** Quando o banco não lista cofrinhos, as movimentações da conta
   corrente com palavras de cofrinho na descrição alimentam um cartão "Cofrinhos (pelo extrato)".
4. **Valor rendendo.** O valor que o banco informa como investido automaticamente
   (`automaticallyInvestedBalance`) aparece na tela, para o usuário comparar com o app do banco.

## Não objetivos

- Traduzir ou mudar a árvore de categorias do Pluggy.
- Mandar categorias de volta ao Pluggy (`updateTransactionCategory`).
- Criar categorias novas no orçamento automaticamente.
- Separar, pelo extrato, um cofrinho do outro. Entradas e retiradas costumam ter textos diferentes,
  então o extrato só dá o total.
- Transformar movimentações de cofrinho do extrato em transferências, ou mudar a categoria delas.

## Anti-objetivos

- Nada é gravado no orçamento sem ação do usuário. A exceção é a categoria de uma transação nova
  que chega sem nenhuma, e só depois de o usuário salvar a ligação.
- Nenhuma categoria escolhida pelo usuário, por regra ou pelo aprendizado é sobrescrita.
- Nenhum valor estimado é mostrado como se fosse saldo do banco.
- Nenhum dado financeiro real em testes, capturas, logs ou diagnósticos.

## Restrições

- Compatível com o Actual. Escritas sincronizadas passam pelos writers existentes. Centavos são
  `Long` e datas `YYYYMMDD`.
- O tipo do orçamento nunca muda.
- Strings novas em `values` (inglês) e em pt-rBR, de, es, fr, it, ja, ru e zh-rCN. Nunca em
  `values-en`.
- versionCode 3, versionName "0.3.0".
- Nada copiado do Organizze.

## Abordagens consideradas

1. **Ligação guardada numa preferência sincronizada, aplicada na importação** (escolhida). O
   `raw_synced_data` já tem o `categoryId`. A ligação fica em `groschen-bank-category-map`, um JSON
   `{ "<categoryId do Pluggy>": "<id da categoria do orçamento>" }`. Ela roda depois das regras,
   só em linhas novas que ainda estão sem categoria. Também vale para as linhas antigas, pelo botão.
   Sincroniza entre aparelhos, e o Actual ignora a chave.
2. **Criar regras do Actual.** As regras do Actual não conseguem casar com campos de
   `raw_synced_data`. Seria preciso casar pelo favorecido ou pela descrição, que não carregam a
   categoria do Pluggy. Não serve.
3. **Copiar o texto da categoria para as notas.** Suja as notas e ainda exige regras. Não serve.

Para os cofrinhos, a escolha é usar as contas `investment:` quando existem e o reconhecimento por
palavras quando não existem. As alternativas não servem: pedir ao usuário que marque cada
transação à mão contraria "automático", e criar contas virtuais no orçamento grava dados que o
usuário não pediu.

## Design

### 1. Categorias do banco

**Leitura.** Função pura `BankCategories.fromRaw(rawSyncedData: String?): BankCategory?`, com
`BankCategory(id: String, label: String)`.

- Lê `categoryId` e `category` do JSON achatado.
- Sem `categoryId` não há categoria, porque o id é a chave estável.
- `label` é o `category` quando não está vazio. Caso contrário, é o próprio id.

**Ligação.** Fica na preferência sincronizada `groschen-bank-category-map`.

- `BankCategoryMap.parse(json: String?): Map<String, String>`: JSON inválido ou ausente vira mapa
  vazio.
- `BankCategoryMap.serialize(map): String`.
- Uma entrada cuja categoria do orçamento não existe mais, ou foi apagada, é ignorada na hora de
  aplicar e continua guardada.

**Na importação** (`BankSyncService`), para cada linha nova inserida, depois das regras, a categoria
da ligação é aplicada quando todas estas condições valem:

- a conta tem `account_sync_source` `pluggyai` e está no orçamento (não `offbudget`);
- a linha não é transferência, não é dividida e continua sem categoria depois das regras;
- o `raw_synced_data` tem um `categoryId` ligado a uma categoria viva do orçamento.

A categoria entra na mesma escrita da inserção. Linhas casadas com lançamentos existentes não
mudam de categoria.

**Tela "Categorias do banco"**, em Ajustes, logo abaixo de "Sincronização bancária":

- Uma linha por categoria do Pluggy vista nas transações `pluggyai` do orçamento aberto, ordenadas
  da mais usada para a menos usada. Cada linha mostra o nome do Pluggy, quantas transações têm essa
  categoria e um seletor com as categorias do orçamento que não estão ocultas, mais "Sem categoria".
- Linha sem ligação salva vem com uma sugestão quando o dicionário `BankCategorySuggestions`
  encontra uma categoria do orçamento. A sugestão aparece marcada como "sugestão" e só vale depois
  de "Salvar".
- O dicionário liga palavras do nome do Pluggy, em inglês, a palavras de nomes de categoria em
  português e em inglês. A comparação ignora maiúsculas e acentos. Exemplos: food/restaurant →
  alimentação/restaurante; groceries/supermarket → mercado/supermercado;
  transport/taxi/ride/fuel/gas → transporte/combustível; health/pharmacy → saúde/farmácia;
  education → educação; housing/rent → moradia/aluguel; utilities/electricity/water/telecom →
  contas/luz/água/internet/telefone; leisure/entertainment/streaming → lazer; shopping → compras;
  income/salary → salário/renda; taxes → impostos; bank fees → tarifas; insurance → seguro;
  travel → viagem; pets → pets/animais. A lista exata fica a critério de quem implementa.
- "Salvar" grava a preferência.
- "Aplicar às transações sem categoria" mostra quantas transações serão alteradas e pede
  confirmação. Depois categoriza, numa só escrita sincronizada, as linhas antigas que valem as
  mesmas condições da importação. Nenhuma outra linha muda.
- Estado vazio, quando ainda não há transações do Pluggy: "As categorias aparecem depois da
  primeira sincronização com o Pluggy."

### 2. Tela Cofrinhos

Entradas: o bloco "Cofrinhos" do Início, que passa a aparecer também quando só há cofrinhos pelo
extrato, e o menu da tela Contas ("Cofrinhos").

Um cartão por cofrinho listado (conta `investment:` aberta):

- nome e saldo da conta;
- no mês selecionado, "Entrou" (soma das linhas positivas que não são rendimento), "Saiu" (soma
  das negativas) e "Rendeu" (linhas de rendimento `groschen-yield-`). O saldo inicial não conta
  como entrada (regra da 0.2.0);
- tocar abre o registro da conta.

Um cartão "Cofrinhos (pelo extrato)" por conta corrente `pluggyai`, quando ela tem movimentações
reconhecidas:

- no mês, "Guardou" (soma, em valor positivo, das saídas reconhecidas) e "Retirou" (soma das
  entradas reconhecidas);
- "Guardado desde <data da linha mais antiga importada>", que é a soma de tudo o que foi guardado
  menos o que foi retirado no período importado. O rótulo diz que é o período, não o saldo;
- tocar abre a lista dessas movimentações, as mais novas primeiro.

**Reconhecimento.** Função pura `CofrinhoStatement.matches(text, keywords): Boolean`, que compara
ignorando maiúsculas e acentos.

- Uma linha é reconhecida quando o favorecido, o favorecido importado ou as notas contêm uma das
  palavras-chave.
- Palavras padrão: `cofrinho`, `reserva`, `reservado`, `caixinha`, `dinheiro guardado`.
- O usuário edita a lista na própria tela Cofrinhos ("Palavras do extrato"). A lista fica na
  preferência sincronizada `groschen-cofrinho-keywords` (JSON de textos). Lista vazia desliga o
  reconhecimento.
- Linhas de contas `investment:` e transferências já pareadas não entram.

**Valor rendendo.** A cada sincronização com o Pluggy no aparelho, o `automaticallyInvestedBalance`
de cada conta corrente é guardado só no aparelho, com a data. Pelo servidor Actual esse campo não
chega, e a linha não aparece. Escolha minha: guardar é melhor que recalcular, porque o valor só
existe na resposta do Pluggy. Não vai para o orçamento, nem para backup ou
diagnóstico.

- A tela mostra, por conta: "O banco informa como rendendo: X (atualizado em <data>)".
- Mostra também a nota "Esse valor já está somado ao saldo da conta desde a 0.2.0".
- Sem valor guardado, a linha não aparece.

Estado vazio da tela: "Nenhum cofrinho encontrado. Vincule os cofrinhos em Sincronização bancária,
ou ajuste as palavras do extrato." Seguido de um botão que abre as palavras.

### 3. Documentação e versão

- README (seções de categorias e cofrinhos), `docs/FEATURES.md`, `CHANGELOG.md` (seção
  `## Groschen 0.3.0 - <data>`), `BACKEND_PARITY.md` (as duas preferências novas, e que a
  categoria do Pluggy vem de `raw_synced_data`) e HANDOFF.
- Capturas novas com dados sintéticos: "Categorias do banco" e "Cofrinhos", nos temas claro e
  escuro.
- APK debug `dist/groschen-0.3.0-debug.apk`, conferido com `apksigner`/`aapt2`.

## O que fica para quem implementa

- O lugar exato dos itens de menu e o desenho dos cartões, dentro do visual da 0.2.0 (tokens de
  `Spacing`, cores do tema, algarismos tabulares).
- A lista final do dicionário de sugestões.
- Como a tela de categorias busca as categorias vistas: consulta SQL sobre `raw_synced_data` ou
  leitura em Kotlin. Precisa responder rápido com alguns milhares de linhas.

## Limites honestos

- Os nomes das categorias do Pluggy vêm em inglês e são mostrados como chegam.
- O reconhecimento pelo extrato depende do texto que o Mercado Pago manda. Se as palavras padrão
  não pegarem nada, o usuário ajusta a lista. Só o uso real mostra quais são os textos.
- "Guardado desde" cobre só o período importado (até 90 dias na primeira sincronização), não o
  saldo real do cofrinho.
