# LabTrack API

Backend do LabTrack — sistema de controle de emprestimo de equipamentos de laboratorio. API REST em Spring Boot, com schema versionado via Flyway em PostgreSQL.

## Stack

- Java 17
- Spring Boot 4.1.0 (Web, Data JPA, Security, Validation)
- Gradle (Gradle Wrapper incluido, nao precisa instalar Gradle)
- PostgreSQL 16 (via Docker Compose)
- Flyway (versionamento de schema)
- springdoc-openapi (Swagger UI)
- Lombok

## Estrutura de pacotes

```
src/main/java/com/labtrack/labtrack/
├── LabtrackApplication.java
├── config/          # configuracoes gerais do Spring
├── controller/      # endpoints REST (login de tecnico; demais endpoints ainda nao implementados)
├── service/         # regras de negocio (ainda nao implementado)
├── repository/      # acesso a dados (TechnicianRepository)
├── model/           # entidades JPA (10 tabelas do dominio)
├── dto/             # objetos de transferencia de dados
├── exception/       # tratamento de erros
└── security/        # autenticacao JWT e protecao das rotas
```

O schema do banco fica em `src/main/resources/db/migration/` (Flyway) e o diagrama ER de referencia em `docs/LabTrack_DB.drawio`.

## Como rodar (do zero, sem passos manuais alem destes)

Pre-requisitos: JDK 17+ e Docker Desktop rodando.

```bash
docker compose up -d
./gradlew bootRun
```

A API sobe em `http://localhost:8080`. O Flyway aplica o schema automaticamente no start.

Swagger UI: http://localhost:8080/swagger-ui.html

## Rodar os testes

Com o Postgres do `docker compose up -d` no ar (o teste de integracao conecta nele):

```bash
./gradlew test
```

Isso inclui um teste de integracao que confirma que as 10 tabelas do dominio (professor, student, technician, project, equipment, status_history, loan, loan_item, loan_return, notification) existem apos a migration.

## Parar o banco de dados

```bash
docker compose down
```

Para remover tambem os dados persistidos:

```bash
docker compose down -v
```

## Seguranca

Login via `POST /api/auth/login` com `{ "login": "...", "password": "..." }`, retornando `{ "token": "...", "expiresAt": "..." }` (JWT valido por 8 horas). Todas as demais rotas exigem o header `Authorization: Bearer <token>`; sem token valido a API responde `401`.

A chave de assinatura do JWT vem de `jwt.secret` (`application.yml`), com um valor padrao apenas para dev local — em outros ambientes, defina a variavel de ambiente `JWT_SECRET`.

Tecnico de teste (inserido via `db/seed/V2__seed_test_technician.sql`, so no perfil `dev`):
- login: `tecnico.teste`
- senha: `Senha@123`

## Perfis e dados de exemplo

- `dev` (padrao local): aplica `db/migration` e tambem `db/seed` (tecnico de teste, equipamentos e professores de exemplo).
- `prod`: aplica so `db/migration`, sem dados de exemplo, e exige as variaveis de banco e de JWT.

## Deploy (Docker / Coolify)

A imagem e gerada pelo `Dockerfile` da raiz (build com Gradle, roda com JRE 17 e usuario sem root, porta 8080, perfil `prod`).

Variaveis de ambiente:

| Variavel | Obrigatoria | Descricao |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | nao (padrao `prod` na imagem) | perfil do Spring |
| `DB_URL` | sim | ex.: `jdbc:postgresql://<host>:5432/labtrack` |
| `DB_USER` / `DB_PASSWORD` | sim | credenciais do Postgres |
| `JWT_SECRET` | sim | no minimo 32 caracteres (`openssl rand -base64 64`) |
| `APP_BASE_URL` | sim | URL publica da API, usada nas URLs das fotos |
| `CORS_ALLOWED_ORIGINS` | sim | URLs do front, separadas por virgula |
| `ADMIN_LOGIN` / `ADMIN_PASSWORD` | no primeiro deploy | e-mail e senha do primeiro tecnico, criado so se o banco nao tiver nenhum |
| `ADMIN_NAME` | nao | nome do primeiro tecnico (padrao `Administrador`) |
| `SWAGGER_ENABLED` | nao | `true` liga o Swagger no perfil `prod` |
| `TZ` | nao (padrao `America/Fortaleza`) | fuso horario |

Monte um volume persistente em `/app/uploads` (fotos dos equipamentos). Healthcheck: `GET /actuator/health`.
