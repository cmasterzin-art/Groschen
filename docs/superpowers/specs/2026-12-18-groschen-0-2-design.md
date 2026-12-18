# Groschen 0.2 — design

Data: 2026-12-18. Branch: `versao-0-2`, a partir de `main` em `63c9b2af`.

## 1. Saldo do Mercado Pago que não aparece

### Diagnóstico

O Mercado Pago deixa o dinheiro "rendendo" automaticamente. Na API do Pluggy esse valor não está em
`account.balance`. Ele vem em `bankData.automaticallyInvestedBalance`. O SDK oficial `pluggy-sdk` 0.98
descreve os campos assim:

- `balance`: saldo disponível.
- `automaticallyInvestedBalance`: "Amount held in the account's automatic investment facility".

O Groschen herdou do servidor do Actual a regra de saldo inicial. Na primeira sincronização, o saldo
inicial é `balance - soma dos lançamentos baixados`, sem o valor investido automaticamente. Com quase
todo o dinheiro rendendo, a conta aparece com saldo perto de zero.

Há um segundo problema. O saldo do banco só entra na primeira sincronização de uma conta, como no
Actual. A conta do Mercado Pago que já está vinculada não se corrige sozinha, mesmo depois da
correção acima.

### Decisões

1. **Saldo total da conta corrente.** No caminho do aparelho (Pluggy direto), o saldo de uma conta
   `BANK` é `balance + (bankData.automaticallyInvestedBalance ?: 0)`. Ele vale para o saldo inicial
   e para o `balance_current` gravado a cada sincronização. Cartões (`CREDIT`) não mudam. O caminho
   pelo servidor Actual também não muda.
2. **Conferência com o banco.** Uma conta vinculada mostra um aviso quando o último saldo informado
   pelo banco (`balance_current`) difere do saldo no Groschen. O aviso diz os dois valores e tem o
   botão "Igualar ao banco". Esse botão cria, depois de confirmação, o lançamento de ajuste de
   conciliação que já existe (`createReconciliationAdjustment`), compatível com o Actual. Nada é
   gravado sem um toque do usuário.
3. **Fora do escopo.** Cofrinhos e outros investimentos (`/investments` do Pluggy) ficam para outra
   versão.

## 2. Design

Objetivo: o Groschen ganha identidade própria, deixa de usar o violeta do Actua e fica mais legível
para dinheiro. Nada do Organizze é copiado.

1. **Paleta "Groschen".** É a nova paleta padrão, em verde-escuro com acento cobre, em referência à
   moeda que dá nome ao app. Tem versões clara e escura, com contraste AA (4,5:1) entre cada cor e
   seu texto. Quem já escolheu outra paleta continua com ela. Violeta segue como opção.
2. **Números alinhados.** Os estilos de texto usam algarismos tabulares (`tnum`), então os valores
   não "dançam" em listas.
3. **Ícone do app.** Ícone adaptativo novo, uma moeda cobre com "G" sobre verde, no lugar do ícone
   violeta herdado. Os ícones alternativos continuam disponíveis.
4. **Telas principais revistas com capturas.** Início, Contas, Lançamentos de uma conta e
   Sincronização bancária, em modo claro e escuro, são renderizadas na JVM (Robolectric e
   Roborazzi, só em teste). Depois são revisadas e ajustadas: hierarquia do saldo, espaçamento pelos
   tokens do tema, cores de receita e despesa e textos cortados. As capturas antes e depois vão para
   `docs/superpowers/captures/0.2/`.

## 3. Versão 0.2.0

`versionName` `0.2.0`, `versionCode` 2. APK de depuração assinado com a mesma chave de depuração,
para atualizar por cima sem perder dados. Release `v0.2.0` no GitHub. A sessão na nuvem não pode
criar releases, então os passos manuais vão junto com o APK.

## Restrições

- Formato do Actual intacto: centavos `Long`, datas `YYYYMMDD`, escritas só pelos writers.
- Nenhuma credencial em log, diagnóstico, backup ou Git. Testes só com dados sintéticos.
- Textos novos nos 9 idiomas, além de `tools:locale="en"` no arquivo padrão.
- Bibliotecas novas só como dependência de teste (Robolectric, Roborazzi).
