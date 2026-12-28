# AstroVoluntário

[![CI](https://github.com/iMathCC/AstroVoluntario/actions/workflows/ci.yml/badge.svg)](https://github.com/iMathCC/AstroVoluntario/actions/workflows/ci.yml)
[![Licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-blue)](LICENSE)

API REST que liga voluntários a ONGs. O voluntário cria uma conta e um perfil com cidade, disponibilidade, causas e
habilidades; a ONG consulta esses perfis sem ver dados pessoais. Feita em Java 17, Spring Boot 4.2 e PostgreSQL 16.

**Situação:** v1.0.0. É um projeto de estudo, para uso local. Leia as [limitações](#limitações) antes de pensar em
publicar.

![Swagger UI com as rotas de voluntários, autenticação, usuários e catálogo](docs/swagger.png)

## Destaques técnicos

- **A aplicação não inicia com chave JWT insegura.** Chave ausente, com menos de 32 bytes ou já publicada neste
  repositório impede o início: [JwtService](src/main/java/com/astrovoluntario/config/JwtService.java).
- **Erros em um formato único.** 401, 403, 404 e 409 têm o mesmo corpo JSON, sem detalhe interno:
  [ErroResposta](src/main/java/com/astrovoluntario/exception/ErroResposta.java) e
  [GlobalExceptionHandler](src/main/java/com/astrovoluntario/exception/GlobalExceptionHandler.java).
- **A ONG recebe um DTO próprio, sem os campos pessoais.** Um campo novo no perfil não chega a ela por acidente:
  [VoluntarioResumoDTO](src/main/java/com/astrovoluntario/dto/VoluntarioResumoDTO.java).
- **Dois cadastros simultâneos com o mesmo e-mail criam uma conta só.** Quem garante é um índice único no banco:
  [V9](src/main/resources/db/migration/V9__unique_email_ignorando_maiusculas.sql) e
  [ConcorrenciaTest](src/test/java/com/astrovoluntario/integration/ConcorrenciaTest.java).
- **Migrations que param em vez de adivinhar.** Se os dados existentes conflitam com a regra nova, a migration falha
  com o motivo e não altera nada:
  [V10](src/main/resources/db/migration/V10__check_papel.sql) e
  [MigracaoTest](src/test/java/com/astrovoluntario/integration/MigracaoTest.java).
- **Testes com PostgreSQL real**, em contêiner, e com o filtro de segurança completo:
  [IntegrationTest](src/test/java/com/astrovoluntario/integration/IntegrationTest.java).

## Arquitetura

```text
Requisição -> filtro JWT -> Controller -> Service -> Repository -> PostgreSQL

User (1) -- (0..1) Voluntario (N) -- (N) Causa
                              (N) -- (N) Habilidade
```

O código fica em [src/main/java/com/astrovoluntario](src/main/java/com/astrovoluntario), separado por camada. O
esquema do banco é criado por 10 [migrations Flyway](src/main/resources/db/migration).

## Como rodar

Você precisa de Docker com Compose, Git, `curl` e `openssl`. Os comandos são para um terminal bash ou zsh (Linux,
macOS ou WSL).

**1. Clone e crie o `.env`.** A chave JWT e a senha do primeiro ADMIN são geradas e gravadas sem aparecer na tela.

```bash
git clone https://github.com/iMathCC/AstroVoluntario.git
cd AstroVoluntario
grep -v '^JWT_SECRET_KEY=' .env.example > .env
chmod 600 .env
echo "JWT_SECRET_KEY=$(openssl rand -base64 48)" >> .env
echo "ADMIN_EMAIL=admin@example.com" >> .env
echo "ADMIN_PASSWORD=$(openssl rand -hex 16)" >> .env
```

**2. Suba a API e o banco.** O segundo comando espera a API responder e mostra `200`.

```bash
docker compose up --build -d
curl -s -o /dev/null -w '%{http_code}\n' --retry 60 --retry-delay 2 --retry-all-errors http://localhost:8080/api-docs
```

Se não aparecer `200`, veja o motivo com `docker compose logs app`.

**3. Faça login como ADMIN e liste as causas.** A senha é lida do `.env`.

```bash
TOKEN=$(printf '{"email":"admin@example.com","senha":"%s"}' "$(grep '^ADMIN_PASSWORD=' .env | cut -d= -f2)" \
  | curl -s -H 'Content-Type: application/json' -d @- http://localhost:8080/auth/login \
  | sed 's/.*"token":"\([^"]*\)".*/\1/')
curl -s -H "Authorization: Bearer $TOKEN" http://localhost:8080/causas
```

**4. Tire a senha do ADMIN do `.env`.** Ela só serve para o primeiro início. Antes, copie-a do arquivo para um
gerenciador de senhas: não há como recuperá-la depois. O comando apaga também `ADMIN_EMAIL`, porque a aplicação não
inicia com só uma das duas, e recria o contêiner sem elas.

```bash
sed -i.bak '/^ADMIN_/d' .env && rm .env.bak
docker compose up -d
```

As rotas ficam em <http://localhost:8080/swagger-ui/index.html>. No botão "Authorize", cole só o token, sem `Bearer`.

Para parar, use `docker compose down`; os dados continuam no volume. A API e o PostgreSQL (porta 5434) só aceitam
conexões da própria máquina. Para mudar portas, use `API_PORT`, `POSTGRES_PORT` e `API_BIND` no `.env`. Evite `$` nos
valores do `.env`, porque o Compose e o Spring podem interpretá-lo.

### Com Maven

Requer Java 17. Com o `.env` do passo 1, este caminho usa só o banco do Compose e roda a API fora do Docker:

```bash
docker compose stop app
docker compose up -d postgres
DB_URL=jdbc:postgresql://localhost:5434/astrovoluntario ./mvnw spring-boot:run
```

## Rotas

Código de resposta de uma requisição válida, por papel:

| Rota | Sem token | VOLUNTARIO | ONG | ADMIN |
|---|---|---|---|---|
| POST `/auth/register`, `/auth/login` | 200 | 200 | 200 | 200 |
| GET `/causas`, `/habilidades` | 401 | 200 | 200 | 200 |
| GET `/voluntarios/me` | 401 | 200 | 403 | 403 |
| POST `/voluntarios/me/perfil` | 401 | 201 | 403 | 403 |
| PUT `/voluntarios/me/perfil` | 401 | 200 | 403 | 403 |
| GET `/voluntarios` | 401 | 403 | 200, sem dados pessoais | 200 |
| GET `/users` | 401 | 403 | 403 | 200 |
| POST `/users` | 401 | 403 | 403 | 201 |
| POST `/users/register/ong` | 401 | 403 | 403 | 200 |
| POST `/users/register/admin` | 401 | 403 | 403 | 200 |
| Swagger UI e `/api-docs` | 200 | 200 | 200 | 200 |

`/auth/register` sempre cria VOLUNTARIO. Contas de ONG e de ADMIN são criadas por um ADMIN. As listagens de
`/voluntarios` e `/users` são paginadas com `page` (a partir de 0) e `size` (até 100).

A tabela é conferida por [MatrizDeAcessoTest](src/test/java/com/astrovoluntario/integration/MatrizDeAcessoTest.java).

## Testes

```bash
./mvnw -B clean verify
```

Precisa de Java 17 e do Docker em execução, porque os testes de integração sobem um PostgreSQL 16 temporário. O mesmo
comando roda no [CI](.github/workflows/ci.yml) a cada pull request e na main.

## Limitações

- Não há limite de tentativas no login: dá para testar senhas sem parar.
- Não há HTTPS: senhas e tokens passam em texto puro.
- Um token não pode ser revogado; vale até vencer, 24 horas por padrão.
- Não há rota para excluir a conta.
- O Swagger UI e a descrição da API são públicos.
- Nome, cidade e disponibilidade são texto livre. Se alguém escrever um telefone ali, a ONG verá.

Por isso, **não exponha esta API na internet como está**.

## Uso de IA

A primeira versão, de março a outubro de 2026, foi feita em parte com ajuda de IA. A revisão de dezembro de 2026, com as correções de segurança, a atualização do Spring Boot e os testes de integração, foi feita com agentes de IA (Claude Code).

## Licença

[MIT](LICENSE). As mudanças de cada versão estão no [CHANGELOG](CHANGELOG.md).
