# Changelog

## 1.1.0 - 2026-12-28

### O que entrou

- Limite de tentativas de login: 5 por e-mail + IP e 30 por IP a cada 15 minutos, configurável. Ao exceder, a resposta
  é 429 com `Retry-After`.
- `POST /auth/logout`, que encerra todas as sessões da conta.
- Dependabot semanal para Maven, Docker e GitHub Actions.
- O CI também sobe o Docker Compose do zero e testa login e logout.
- README em inglês.

### O que mudou para quem já usava

- **Tokens antigos deixam de valer.** O JWT agora leva a versão da conta. Depois de atualizar, faça login de novo.
- **Banco:** as migrations V11 a V13 removem um índice repetido, criam `users.versao_token` e a tabela
  `tentativas_login`. Nenhum dado existente é alterado.

### Limites

O limite de login usa o IP da conexão. Atrás de um proxy, todos os clientes dividiriam o mesmo limite.

## 1.0.0 - 2026-12-28

Primeira versão publicada.

### O que entrou

- Cadastro e login com JWT, e três papéis: VOLUNTARIO, ONG e ADMIN.
- Perfil do voluntário: criar, consultar e substituir.
- Listagem de voluntários para ADMIN e ONG. A ONG não recebe dados pessoais.
- Listas de causas e habilidades.
- Cadastro de ONG e de ADMIN, feito por um ADMIN. O primeiro ADMIN é criado por variáveis de ambiente.
- Erros em um formato JSON único, sem detalhe interno.
- Docker Compose com a API e o PostgreSQL, e testes de integração com PostgreSQL real no CI.

### O que mudou para quem já usava

- **Chave JWT obrigatória.** `JWT_SECRET_KEY` não tem mais valor padrão. A aplicação não inicia sem ela, com menos de
  32 bytes ou com um valor de exemplo já publicado. Ao trocar a chave, os tokens antigos deixam de valer.
  A propriedade `jwt.secret` não é mais lida; use a variável `JWT_SECRET_KEY`.
- **Listagens paginadas.** `GET /users` e `GET /voluntarios` devolvem
  `{"itens": [...], "pagina": 0, "tamanho": 20, "total": 1}` em vez de uma lista.
- **Senha mínima.** Cadastros novos exigem de 8 caracteres a 72 bytes. O login de contas antigas não muda.
- **Porta do PostgreSQL no Compose:** de 5433 para 5434. As portas só aceitam conexões da própria máquina.
- **E-mail:** maiúsculas não diferenciam mais contas.
- **Perfil:** `POST /voluntarios/me/perfil` não altera mais nome, e-mail ou senha da conta. Latitude e longitude devem
  vir juntas e dentro dos limites.
- **Spring Boot** de 3.3 para 4.2.

### Antes de atualizar um banco existente

As migrations V9 e V10 param, sem alterar nada, se houver contas cujo e-mail só difere em maiúsculas ou papéis
diferentes de VOLUNTARIO, ONG e ADMIN. Para conferir antes:

```sql
SELECT lower(email), array_agg(id) FROM users GROUP BY 1 HAVING count(*) > 1;
SELECT id, role FROM users WHERE role NOT IN ('VOLUNTARIO', 'ONG', 'ADMIN');
```

### Limites

Sem limite de tentativas no login, sem HTTPS, sem revogação de token e sem exclusão de conta. O Swagger é público, e
campos de texto livre podem conter dados pessoais. Não exponha na internet como está.
