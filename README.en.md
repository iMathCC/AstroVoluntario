# AstroVoluntário

[Português](README.md) · **English**

[![CI](https://github.com/iMathCC/AstroVoluntario/actions/workflows/ci.yml/badge.svg)](https://github.com/iMathCC/AstroVoluntario/actions/workflows/ci.yml)
[![MIT license](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

REST API that connects volunteers to NGOs. A volunteer creates an account and a profile with city, availability, causes
and skills. An NGO can view these profiles without seeing personal data. Built with Java 17, Spring Boot 4.2 and
PostgreSQL 16.

**Status:** v1.0.0. This is a study project, for local use. Read the [limitations](#limitations) before thinking about
publishing it.

![Swagger UI with the routes for volunteers, authentication, users and catalog](docs/swagger.png)

## Technical decisions

- **The application does not start with an unsafe JWT key.** A missing key, a key under 32 bytes or one already published
  in this repository stops the startup: [JwtService](src/main/java/com/astrovoluntario/config/JwtService.java).
- **Concurrent logins cannot get past the attempt limit.** Each attempt is counted in the database before the password is
  checked, in a single SQL statement. The table stores an HMAC, never the email or the IP:
  [LimiteDeLogin](src/main/java/com/astrovoluntario/service/LimiteDeLogin.java).
- **Logout really invalidates the token.** The JWT carries a version, which is compared with the account's version on every
  request: [JwtAuthenticationFilter](src/main/java/com/astrovoluntario/config/JwtAuthenticationFilter.java).
- **NGOs get their own DTO, without the personal fields.** A new profile field does not reach them by accident:
  [VoluntarioResumoDTO](src/main/java/com/astrovoluntario/dto/VoluntarioResumoDTO.java).
- **Tests use a real PostgreSQL**, in a container, and the full security filter:
  [IntegrationTest](src/test/java/com/astrovoluntario/integration/IntegrationTest.java).

## How to run

You need Docker with Compose, Git, `curl` and `openssl`, in a bash or zsh terminal (Linux, macOS or WSL).

**1. Clone and create the `.env` file.** The JWT key and the password of the first ADMIN are generated and saved without
being shown.

```bash
git clone https://github.com/iMathCC/AstroVoluntario.git
cd AstroVoluntario
grep -v '^JWT_SECRET_KEY=' .env.example > .env
chmod 600 .env
echo "JWT_SECRET_KEY=$(openssl rand -base64 48)" >> .env
echo "ADMIN_EMAIL=admin@example.com" >> .env
echo "ADMIN_PASSWORD=$(openssl rand -hex 16)" >> .env
```

**2. Start the API and the database.** The second command waits for the API and prints `200`.

```bash
docker compose up --build -d
curl -s -o /dev/null -w '%{http_code}\n' --retry 60 --retry-delay 2 --retry-all-errors http://localhost:8080/api-docs
```

**3. Log in as ADMIN and list the causes.** The password is read from `.env`.

```bash
TOKEN=$(printf '{"email":"admin@example.com","senha":"%s"}' "$(grep '^ADMIN_PASSWORD=' .env | cut -d= -f2)" \
  | curl -s -H 'Content-Type: application/json' -d @- http://localhost:8080/auth/login \
  | sed 's/.*"token":"\([^"]*\)".*/\1/')
curl -s -H "Authorization: Bearer $TOKEN" http://localhost:8080/causas
```

**4. Remove the ADMIN password from `.env`.** It is only used on the first start. Copy it to a password manager first:
there is no way to recover it later.

```bash
sed -i.bak '/^ADMIN_/d' .env && rm .env.bak
docker compose up -d
```

The routes are at <http://localhost:8080/swagger-ui/index.html>. To stop, use `docker compose down`; the data stays in the
volume. The API and the database only accept connections from your own machine.

To run the tests, you need Java 17 and Docker running: `./mvnw -B clean verify`.

## Routes

Status code of a valid request, by role:

| Route | No token | VOLUNTARIO (volunteer) | ONG (NGO) | ADMIN |
|---|---|---|---|---|
| POST `/auth/register`, `/auth/login` | 200 | 200 | 200 | 200 |
| POST `/auth/logout` | 401 | 204 | 204 | 204 |
| GET `/causas`, `/habilidades` (causes, skills) | 401 | 200 | 200 | 200 |
| GET `/voluntarios/me` | 401 | 200 | 403 | 403 |
| POST `/voluntarios/me/perfil` | 401 | 201 | 403 | 403 |
| PUT `/voluntarios/me/perfil` | 401 | 200 | 403 | 403 |
| GET `/voluntarios` | 401 | 403 | 200, without personal data | 200 |
| GET `/users` | 401 | 403 | 403 | 200 |
| POST `/users` | 401 | 403 | 403 | 201 |
| POST `/users/register/ong` | 401 | 403 | 403 | 200 |
| POST `/users/register/admin` | 401 | 403 | 403 | 200 |
| Swagger UI and `/api-docs` | 200 | 200 | 200 | 200 |

- `/auth/register` always creates a VOLUNTARIO. Only an ADMIN creates ONG and ADMIN accounts.
- `/auth/logout` ends **all** sessions of the account, on every device.
- `/auth/login` accepts 5 attempts per email + IP and 30 per IP every 15 minutes. After that it answers 429 with
  `Retry-After`, even if the password is right.

## Limitations

- The login limit uses the connection IP and ignores `X-Forwarded-For`. Behind a proxy, all clients would share one limit.
- Someone with many IPs, such as a whole IPv6 network, gets a separate limit for each one.
- The limit window is fixed: around the end of one and the start of the next, up to twice the attempts fit in a short time.
- Registration has no attempt limit, and its 409 reveals that an email already has an account.
- There is no HTTPS: passwords and tokens travel in plain text.
- There is no route to delete an account.
- The Swagger UI and the API description are public.
- Name, city and availability are free text. If someone writes a phone number there, the NGO will see it.

For these reasons, **do not expose this API to the internet as it is**.

## Use of AI

The first version, from March to October 2026, was made partly with help from AI. The December 2026 review, with the
security fixes, the Spring Boot upgrade and the integration tests, was made with AI agents (Claude Code).

## License

[MIT](LICENSE). The changes in each version are in the [CHANGELOG](CHANGELOG.md), in Portuguese.
