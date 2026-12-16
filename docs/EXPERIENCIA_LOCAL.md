# Groschen para uso pessoal no Brasil

O objetivo é que a pessoa consiga responder a três perguntas ao abrir o aplicativo. Quanto tenho nas contas? Como está o resultado do mês? Quanto vou pagar no cartão? O Organizze é a referência funcional para essas tarefas. Esta análise parte dos fluxos e do código do Groschen. A interface usa os componentes Compose e os temas do próprio projeto.

## O que mudou

| Fluxo | Dificuldade encontrada | Mudança |
| --- | --- | --- |
| Primeiro uso | A primeira ação destacada pedia um servidor e o painel ficava oculto. | A criação local aparece primeiro. Nas boas-vindas, a barra de abas dá lugar a um atalho para Gerenciar. No primeiro uso local sem preferências salvas, o painel abre em Início e a barra mantém o botão de lançamento no centro. |
| Primeira conta | Uma tela com saldo zero não explicava o próximo passo. | Início e Contas oferecem cadastro manual ou conexão via Meu Pluggy. O cadastro manual funciona offline. |
| Saldo inicial | O filtro eliminava a vírgula e podia converter `12,50` em `1250`. | O formulário preserva a entrada, aceita `1.234,56` e valores negativos e bloqueia entradas ambíguas como `1.234`. |
| Leitura do mês | Os valores podiam ficar truncados em três colunas. O cálculo usava o mês de hoje mesmo ao consultar outro mês. | Receitas e despesas têm linhas próprias e o resultado fica destacado. O cálculo segue o mês selecionado. Os saldos de contas e os vencimentos de cartões continuam atuais. |
| Conexão bancária | O orçamento local mostrava opções que dependiam de servidor e instruções contraditórias sobre credenciais. | A tela abre na configuração do Meu Pluggy. Há acesso ao painel oficial e ao guia. Depois de salvar, a busca de contas ganha destaque. |
| Privacidade | Uma sessão do Actual salva para outro orçamento podia influenciar o destino das credenciais. | A conexão bancária de um orçamento local usa o aparelho. O modo de demonstração não oferece conexões reais. A remoção exige confirmação e informa o alcance sobre outros orçamentos. |

## O que funciona sem internet

| Ação | Onde acontece | Comportamento esperado |
| --- | --- | --- |
| Lançar, editar ou consultar gastos | Banco de dados do orçamento no aparelho | O orçamento continua acessível em modo avião. Saldos bancários refletem apenas o que já foi importado ou registrado. |
| Autorizar um banco | Meu Pluggy e banco | Exige internet e consentimento. O usuário configura a aplicação no painel do Pluggy e traz os identificadores para o Groschen. |
| Atualizar o extrato | Conexão do aparelho com a API do Pluggy | A atualização manual permite conferir o resultado na hora. O Android também agenda uma tentativa diária para contas vinculadas e abertas do orçamento ativo, sem garantia de horário. |
| Recuperar dados em outro aparelho | Cópia de segurança escolhida pelo usuário | Restaurar o orçamento e configurar novamente as credenciais. O banco não tem os lançamentos manuais, regras e categorias do Groschen. |

A principal dificuldade restante é alternar entre o painel do Pluggy e o celular para copiar credenciais. Uma melhoria seria retomar a configuração na etapa em que a pessoa parou, sem persistir o segredo digitado antes da confirmação. Antes de prometer autorização inteiramente dentro do aplicativo, é preciso verificar quais fluxos o plano pessoal permite. Incluir uma chave compartilhada no APK exporia a chave a qualquer pessoa que o instalasse.

## Próximas prioridades

1. **Conferência da importação.** Mostrar em português, por conta, o horário da última atualização, quantos lançamentos entraram, quantos coincidiram com registros manuais e se é necessário renovar o consentimento. Validar com um lançamento manual seguido de duas importações do mesmo extrato. A despesa deve aparecer uma única vez.
2. **Contas a pagar.** Reunir vencimentos da semana, faturas e agendamentos em uma lista ordenada por data. Separar valores previstos dos já realizados e testar fatura parcialmente paga e transferência de pagamento. O resultado mensal deve continuar contando a compra apenas uma vez.
3. **Recuperação dos dados.** Exibir no orçamento local a data do último backup concluído, com atalho para criar uma cópia. Validar a restauração em um perfil limpo e orientar a reconexão ao Pluggy. As credenciais bancárias devem continuar fora do arquivo.

## Roteiro de validação manual

- Em uma instalação limpa, ativar o modo avião, criar um orçamento, adicionar uma conta com saldo de `1.234,56` e registrar uma despesa de `12,50`. O saldo esperado é `1.222,06` e o resultado do mês é `−12,50`. Fechar e reabrir o app.
- Consultar um mês anterior e voltar ao atual. Conferir o mês no cabeçalho, os totais e os limites. Ativar a ocultação de valores e verificar se as barras de receitas e despesas desaparecem.
- Com internet, abrir **Contas → + → Conectar pelo Meu Pluggy**. Usar somente dados de teste autorizados. Verificar descoberta e vínculo com uma conta existente, falha de autenticação e perda de rede. Cancelar a remoção e verificar que a conexão permanece.
- Repetir o primeiro uso com fonte grande, tela estreita e TalkBack. Conferir o acesso aos botões com o teclado aberto. Testar também um orçamento com abas personalizadas para confirmar que a ordem se mantém.
