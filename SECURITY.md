# Política de segurança

O Groschen guarda credenciais do servidor Actual, chaves de criptografia de backups e dados de orçamento. É um
projeto pessoal, mantido sem prazo de resposta garantido.

## Como relatar uma vulnerabilidade

Relate problemas de segurança **em particular**, não em issue ou pull request públicos: no
[repositório do Groschen](https://github.com/cmasterzin-art/Groschen), abra a aba **Security** e escolha
**Report a vulnerability**.

Inclua a versão do Groschen (Ajustes → Sobre), a versão do Android e o aparelho, o que você fez, o que esperava e o que
aconteceu. Não envie orçamentos reais, endereços de servidor, senhas, tokens nem outras credenciais: use um orçamento
sintético e redija o que precisar mostrar.

## Escopo

- Dentro: o app Groschen e a forma como ele guarda credenciais, chaves, backups e dados locais.
- Fora: o servidor e o protocolo do Actual (relate ao [Actual Budget](https://github.com/actualbudget/actual/security)),
  problemas do Actua original que não dependem das mudanças do Groschen (relate no
  [repositório do Actua](https://github.com/azimul-kabir/actua)), o Android e serviços de terceiros, e ataques que exigem
  um aparelho desbloqueado, com root ou já controlado pelo atacante.

Teste só com as suas próprias instalações, servidores e contas.
