# Groschen — Conexão bancária direta pelo Pluggy (sem servidor)

Data: 2026-12-16. Aprovado na conversa: o dono aceita criar uma conta gratuita no Pluggy (Meu Pluggy,
uso pessoal) e fazer uma preparação única no site.

## Intenção

Lançamentos das contas e cartões chegam sozinhos ao Groschen, como no Organizze, **sem servidor próprio e sem
mensalidade**. O dono não vai hospedar um servidor Actual nem pagar um. O app fala direto com a API do Pluggy a
partir do celular.

## Objetivos

- Em Ajustes, uma tela "Conexão bancária (Pluggy)" para colar o Client ID e o Client Secret do Pluggy e
  adicionar as conexões (Item IDs) feitas no Meu Pluggy.
- Para cada conexão, listar as contas e cartões que o Pluggy devolve e ligar cada um a uma conta do Groschen
  (existente ou nova), pelo fluxo de vinculação que o app já tem para a sincronização bancária.
- Sincronizar ao abrir o app, ao puxar para atualizar (os mesmos gatilhos da sincronização bancária atual) e uma
  vez por dia em segundo plano, com rede disponível.
- Os lançamentos baixados passam pelo mesmo caminho de hoje (`BankSyncService` → regras → `ActualTransactionWriter`
  → `applyLocalMessages`), com a mesma deduplicação por `financial_id` e por semelhança, inclusive com o que veio
  por notificação ou extrato.
- Funciona em orçamento local e em orçamento ligado a servidor.

## Não objetivos

- Iniciar conexões com bancos de dentro do app (o widget Pluggy Connect exige um token criado com a chave
  comercial). As conexões são criadas no Meu Pluggy, no site.
- Pagamentos, Pix iniciado pelo app, investimentos (Parte 5), saldo de cartão por fatura (Parte 2).
- Outros agregadores (SimpleFIN, GoCardless etc.) sem servidor.

## Antiobjetivos (seria um fracasso mesmo funcionando)

- O Client Secret ou dados bancários aparecem em log, diagnóstico, backup de ajustes, Git ou chat.
- Um lançamento importado duas vezes, ou um lançamento manual apagado/alterado pela sincronização.
- Um orçamento deixa de abrir ou sincronizar no Actual por causa de algo que o Groschen gravou.
- A sincronização em segundo plano gasta bateria ou dados de forma perceptível (mais de uma vez por dia, ou em
  rede medida sem necessidade).

## Restrições

- Formato do Actual intacto: centavos `Long`, datas `YYYYMMDD`, escritas só pelos writers e `applyLocalMessages`.
- As contas vinculadas usam a mesma fonte do Actual, `account_sync_source = 'pluggyai'`, e o `account_id`
  externo do Pluggy. Assim, se o orçamento for para um servidor Actual com Pluggy configurado, ele continua
  sincronizando as mesmas contas sem relink.
- Credenciais ficam **só no aparelho**: Client Secret criptografado com o Android Keystore (mesmo padrão de
  `GoogleDriveTokenStore`); Client ID e Item IDs em preferências do aparelho. Nada disso vai para o orçamento,
  para a sincronização nem para o backup de ajustes (entrar na lista de exclusão de `SettingsBackupPolicy`).
- Rede: só `api.pluggy.ai` (HTTPS). Sem bibliotecas novas: OkHttp e `org.json`, como o resto do app.
- A lógica de conversão dos lançamentos do Pluggy segue a do servidor Actual (`actual-server`, licença MIT):
  portar com crédito em `NOTICE.md`.
- Testes JVM com dados sintéticos e servidor HTTP falso (`MockWebServer`, já usado nos testes de WebDAV).
- Textos novos em todos os 9 idiomas (lint trata tradução ausente como erro).
- Nada do Organizze além da ideia da função.

## Abordagens consideradas

1. **API do Pluggy direto do app, com Meu Pluggy (escolhida).** Gratuito para uso pessoal (até 5 conexões),
   sem servidor. Custa uma preparação única no site e renovação periódica do consentimento no Meu Pluggy.
2. **Servidor Actual (como hoje).** Já funciona, mas exige hospedar ou pagar um servidor: recusado pelo dono.
3. **Open Finance direto.** Só instituições autorizadas pelo Banco Central podem: impossível.
4. **Raspagem com a senha do banco.** Insegura, quebra com qualquer mudança do banco e viola os termos de
   uso: descartada.

## Como funciona (decidido)

- **Fonte do download:** em `BankSyncService`, o ramo `"pluggyai"` usa o cliente direto quando há credenciais
  Pluggy no aparelho; sem elas, continua pedindo ao servidor como hoje. Os dois devolvem `BankSyncDownload`, e
  tudo depois disso não muda.
- **Cliente direto (`PluggyDirectClient`):** autentica com Client ID e Secret (`POST /auth` → `apiKey`, que vale
  por pouco tempo: guardar só em memória e renovar ao expirar), lista as contas de cada Item ID e baixa os
  lançamentos de uma conta a partir da data inicial que `BankSyncService` já calcula (janela de 89 dias),
  paginando até o fim.
- **Conversão:** como o servidor Actual faz para o Pluggy: id do lançamento como `financial_id`, data, valor
  em centavos com o sinal certo (em cartão de crédito, compra é saída), beneficiário a partir do
  estabelecimento ou da descrição, lançamento pendente marcado como não confirmado, e a linha original em
  `raw_synced_data`. O saldo da conta vira o saldo inicial na primeira sincronização, como hoje.
- **Vinculação:** a tela de vinculação existente recebe a lista de contas do cliente direto (nome, tipo,
  final do número, instituição) no lugar da lista do servidor.
- **Segundo plano:** um `PeriodicWorkRequest` diário com rede conectada, que só roda se houver contas Pluggy
  vinculadas e credenciais; cancelado quando as credenciais são removidas.
- **Erros mostrados ao usuário:**
  - credenciais recusadas (401/403): "Client ID ou Secret inválido";
  - conexão com problema no Pluggy (status do item de erro de login, desatualizado ou consentimento vencido):
    "Renove a conexão no Meu Pluggy", com o nome do banco;
  - sem rede ou Pluggy fora do ar: tentar de novo depois, sem marcar a conta como quebrada.
- **Orçamento local:** hoje a sincronização bancária só aparece com servidor conectado. Com credenciais
  Pluggy no aparelho, a entrada "Sincronização bancária" e os gatilhos de sincronizar passam a valer também
  para orçamentos locais (só para o Pluggy).
- **Remover credenciais** apaga Secret, Client ID e Item IDs do aparelho; as contas continuam no orçamento,
  só param de sincronizar.

## Fica a cargo de quem constrói

- Endpoints exatos, paginação e campos da API do Pluggy: conferir na documentação oficial
  (docs.pluggy.ai) e no código Pluggy do servidor Actual antes de escrever o cliente.
- Layout da tela de Ajustes, seguindo os formulários existentes.
- Nomes internos de classes e arquivos.
- Se o Pluggy limitar chamadas, o espaçamento entre elas.

## A verificar (fatos ainda não confirmados)

- Se o consentimento do Meu Pluggy vence em um ano e se o Item ID muda ao renovar. Se mudar, a tela de
  conexões precisa permitir trocar o Item ID de uma conexão sem desvincular as contas.
- Se a listagem de itens (`GET /items`) está indisponível no uso pessoal (relatos dizem que sim): por isso o
  Item ID é digitado.
