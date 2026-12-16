# Groschen

**App pessoal de finanças para Android, em Kotlin e Jetpack Compose.**

Groschen é um fork modificado do [Actua](https://github.com/azimul-kabir/actua), de Azimul Kabir, que por sua vez é um cliente Android do [Actual Budget](https://actualbudget.org/) baseado no [Actuali](https://github.com/MattFaz/actuali), de Matt Farrell. É um projeto pessoal, sem loja, sem compras e sem anúncios.

O objetivo é ter no celular as funções de um app de controle financeiro completo (o Organizze serve só de referência para *quais* funções existem; nada dele é copiado) sem perder a compatibilidade com o Actual Budget.

## O que muda em relação ao Actua

- Identidade própria: `io.github.cmasterzinart.groschen`, nome "Groschen", esquema `groschen://`. Instala ao lado do Actua sem conflito.
- Sem Google Play: sem cobrança, sem avaliação no app, sem prompts de apoio. Ícones do app, cores de destaque, temas Catppuccin, estilos de widget, ícones Lucide, saudação e comemorações ficam liberados para todos.
- Backup no Google Drive só com um client ID OAuth seu (Configurações → Backups); o Groschen não traz um client ID próprio.
- Orçamentos novos podem começar no modo de acompanhamento (receitas, despesas e limites por categoria), e a tela inicial ganha seções no estilo de um app de controle de gastos. Orçamentos existentes ou importados nunca mudam de tipo.

## Funções herdadas do Actua

- Conexão com um servidor Actual (senha ou OpenID), com orçamentos offline e sincronização criptografada, ou orçamentos locais sem servidor.
- Orçamento por envelopes ou acompanhamento, metas, automações `#template`.
- Lançamentos com divisões, transferências, conciliação, filtros, regras e categorização automática como no Actual.
- Leitura de recibos no aparelho (ML Kit), importação de CSV, OFX, QFX, QIF, CAMT.053, XLSX, PDF, SMS e notificações.
- Agendamentos, calendário de contas, cartões de crédito, empréstimos.
- Relatórios e painéis, widgets, atalhos, bloqueio do app e backups criptografados (aparelho, Google Drive ou WebDAV).
- IA opcional, desligada até você informar sua própria chave ou servidor local.

A lista completa está em [docs/FEATURES.md](docs/FEATURES.md) e a compatibilidade com o Actual em [BACKEND_PARITY.md](BACKEND_PARITY.md).

> [!CAUTION]
> O Groschen grava alterações no seu orçamento sincronizado do Actual. Faça backup antes de conectar um cliente novo.

## Como compilar

Requisitos: JDK 25 (o daemon do Gradle usa o toolchain de `gradle/gradle-daemon-jvm.properties`), Android SDK 37 e um `local.properties` com `sdk.dir=`. O app roda no Android 9 ou mais novo.

```sh
./gradlew assembleDebug                      # APK de debug ("Groschen Debug")
./gradlew testInstrumentedUnitTest lintDebug # testes JVM e lint
./gradlew connectedInstrumentedAndroidTest   # testes no aparelho/emulador
```

Para um APK de release assinado, defina `GROSCHEN_KEYSTORE_PATH`, `GROSCHEN_KEYSTORE_PASSWORD`, `GROSCHEN_KEY_ALIAS` e `GROSCHEN_KEY_PASSWORD` no ambiente e rode `./gradlew assembleRelease`. A chave e as senhas nunca vão para o Git.

Orientações para quem mexe no código (inclusive agentes): [AGENTS.md](AGENTS.md).

## Créditos e licença

- [Actua](https://github.com/azimul-kabir/actua), de Azimul Kabir (GPL-3.0), base direta deste fork.
- [Actuali](https://github.com/MattFaz/actuali), de Matt Farrell (MIT).
- [Actual Budget](https://github.com/actualbudget/actual), de James Long e colaboradores (MIT).

Os demais créditos estão em [NOTICE.md](NOTICE.md). O Groschen não é afiliado nem endossado por nenhum desses projetos.

O Groschen é software livre sob a [GNU General Public License v3.0](LICENSE).
