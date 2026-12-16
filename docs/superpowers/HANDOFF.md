# Passagem de trabalho (2026-12-16)

Estado do Groschen ao sair da sessão local para a nuvem.

## Decidido

- Groschen é um fork pessoal do **Actua** (https://github.com/azimul-kabir/actua, GPL-3.0),
  completado com as funções do Organizze. O Organizze é apenas **referência de funções**:
  nenhum código, recurso gráfico, texto ou visual dele entra no projeto.
- Modelo de orçamento padrão: acompanhamento (estilo Organizze); envelopes como opção avançada.
- Ordem: Parte 1 (base), depois 2 (cartão: parcelas e fatura), 3 (pendentes e previsão),
  4 (equilíbrio financeiro), 5 (investimentos).
- O design da Parte 1 está em
  `docs/superpowers/specs/2026-12-16-groschen-base-design.md`, aprovado para planejamento.

## Próximo passo

1. Escrever o plano de implementação da Parte 1 a partir do design (skill
   `superpowers:writing-plans`).
2. Preparar o código:
   ```sh
   git remote add upstream https://github.com/azimul-kabir/actua
   git fetch upstream
   git switch -c parte-1-base
   git merge upstream/main --allow-unrelated-histories   # conflito trivial em README.md
   ```
3. Build e testes: o Actua exige JDK 25 para o daemon do Gradle (bytecode Java 17) e o
   Android SDK 37. Comandos de validação estão no `AGENTS.md` do Actua; o flavor
   `playstore` deixa de existir na Parte 1.

## Funções do Organizze que o Actua não tem (para as Partes 2 a 5)

Compras parceladas no cartão; fatura como tela própria (pagar, ajustar, mover compra
entre faturas); lançamentos pendentes e não pagos, saldo previsto e conciliação previsto ×
realizado; equilíbrio financeiro (categorias essenciais × renda); investimentos
(patrimônio, posições, renda fixa, movimentações). O Actua já tem cartões com
fechamento e vencimento, importação por notificação, Pluggy (pelo servidor Actual),
etiquetas, anexos, relatórios, IA opcional e pt-BR.

## Ferramentas e linha de base (Parte 1, Tarefa 1)

- JDK 25: OpenJDK 25.0.5.1 do conda-forge (`conda.anaconda.org`), extraído em `/opt/jdk25`.
  O download automático do Gradle (api.foojay.io) e os binários do GitHub não estão liberados na rede da nuvem.
- Android SDK em `/opt/android-sdk`: `platforms;android-37.0`, `build-tools;37.0.0`, `platform-tools`
  (exige o host `dl.google.com`, liberado no ambiente de nuvem "groschen").
- `local.properties` com `sdk.dir=/opt/android-sdk` (ignorado pelo Git).
- O Maven Central devolve 429 com muitos downloads paralelos. Rodar com
  `--max-workers=2 -Dorg.gradle.internal.repository.max.retries=8 -Dorg.gradle.internal.repository.initial.backoff=2000`
  até o cache do Gradle estar cheio.
- Linha de base no merge `e37ad5c3`, antes de qualquer mudança:
  `./gradlew assembleDebug testPlaystoreInstrumentedUnitTest lintPlaystoreDebug` → sucesso;
  2.366 testes JVM, 0 falhas; lint com 0 erros.
- Sem emulador neste ambiente: testes instrumentados e capturas ficam para um aparelho ou um emulador fora daqui.
