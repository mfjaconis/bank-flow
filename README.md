# BankFlow

[![CI](https://github.com/mfjaconis/bank-flow/actions/workflows/ci.yml/badge.svg)](https://github.com/mfjaconis/bank-flow/actions/workflows/ci.yml)

Plataforma bancária em microserviços com **Java 21** e **Spring Boot**. O cliente fala apenas com o **API Gateway**; autenticação, contas e transferências ficam em serviços separados, com processamento assíncrono via **RabbitMQ**.

## Stack

| Camada | Tecnologia |
|--------|------------|
| Runtime | Java 21, Spring Boot 4.1, Spring Cloud Gateway 2025.1 |
| Build | Maven multi-módulo (`mvnw` / `mvnw.cmd`) |
| Dados | PostgreSQL 16, Spring Data JPA |
| Cache / rate limit | Redis 7, Bucket4j |
| Mensageria | RabbitMQ 3.13 (transferências assíncronas) |
| E-mail (local) | Mailpit (SMTP `1025`, UI `8025`) |
| Auth | JWT (HS256), refresh token opaco com rotação, Argon2 |
| HTTP entre serviços | RestClient |
| Docs | springdoc OpenAPI / Swagger UI |
| CI | GitHub Actions (`mvn test`) |

## Arquitetura

```text
Cliente (Postman / front)
        │
        ▼
  api-gateway :8080
   ├─ JWT na borda → injeta X-User-Id / X-User-Role
   ├─ Rate limit (Redis)
   └─ Rotas:
        /auth/**      → auth-service      :8084
        /accounts/**  → account-service   :8081
        /transfers/** → transfer-service  :8082
```

### Fluxo de transferência (assíncrono)

```text
POST /transfers (PENDING)
        │
        ▼
transfer-service ──► RabbitMQ (TransferRequested)
        │
        ▼
account-service  debit/credit + idempotência (processed_events)
        │
        ▼
RabbitMQ (COMPLETED / FAILED) ──► transfer-service
        │
        ├─ atualiza status (COMPLETED / FAILED)
        ├─ audit_transfer_logs (banco)
        └─ e-mail ao usuário (e-mail resolvido no auth-service via API interna)
```

| Serviço | Porta | Responsabilidades |
|---------|-------|-------------------|
| `api-gateway` | 8080 | JWT, rate limit, roteamento, Swagger agregado |
| `auth-service` | 8084 | Register, login, refresh token, logout global, `/me`; provisiona conta no registro |
| `account-service` | 8081 | Contas, saldo, settlement de transferências (consumer RabbitMQ) |
| `transfer-service` | 8082 | Transferências com idempotência, publish/consume de eventos, e-mail, auditoria |

No **registro**, o `auth-service` chama o `account-service` via HTTP. Se a criação da conta falhar, o usuário é removido (rollback) e a API responde `503`.

## Pré-requisitos

- JDK 21+
- Docker + Docker Compose
- Maven Wrapper (incluso no repositório)

## Infraestrutura local

Na raiz do projeto:

```powershell
docker compose up -d
```

| Container | Portas | Credenciais padrão |
|-----------|--------|--------------------|
| Postgres | `5432` | `bankflow` / `postgres` |
| Redis | `6379` | — |
| RabbitMQ | `5672`, UI `15672` | `bankflow` / `bankflow` |
| Mailpit | SMTP `1025`, UI `8025` | — |

Bancos criados no init: `auth`, `accounts`, `transfers`.

## Variáveis de ambiente

Cada serviço carrega um `.env` local (gitignored) via **dotenv-java** na inicialização. Crie os arquivos a partir dos exemplos abaixo.

### auth-service/.env

```env
DB_URL_AUTH=jdbc:postgresql://localhost:5432/auth
DB_USERNAME=bankflow
DB_PASSWORD=postgres
INTERNAL_API_KEY=bankflow-local-internal-api-key
```

### account-service/.env

```env
DB_URL_ACCOUNT=jdbc:postgresql://localhost:5432/accounts
DB_USERNAME=bankflow
DB_PASSWORD=postgres
```

### transfer-service/.env

```env
DB_URL_TRANSFER=jdbc:postgresql://localhost:5432/transfers
DB_USERNAME=bankflow
DB_PASSWORD=postgres
INTERNAL_API_KEY=bankflow-local-internal-api-key
```

### Variáveis compartilhadas (opcionais)

| Variável | Default local | Onde |
|----------|---------------|------|
| `JWT_SECRET` | chave de dev no YAML | gateway + auth (**mesmo valor**) |
| `INTERNAL_API_KEY` | ver acima | auth + transfer (API interna) |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | gateway + auth |
| `RABBITMQ_*` | `localhost:5672`, `bankflow`/`bankflow` | account + transfer |
| `MAIL_HOST` / `MAIL_PORT` | `localhost` / `1025` | transfer (Mailpit) |
| `AUTH_SERVICE_URI` | `http://localhost:8084` | gateway, transfer |
| `ACCOUNT_SERVICE_URI` | `http://localhost:8081` | gateway, auth, transfer |
| `TRANSFER_SERVICE_URI` | `http://localhost:8082` | gateway |

## Rodar os serviços

Com a infra Docker ativa, suba **nesta ordem** (terminais separados):

```powershell
cd C:\Projects\BankFlow

# 1) account-service (auth depende dele no register)
cd account-service
..\mvnw.cmd spring-boot:run

# 2) auth-service
cd ..\auth-service
..\mvnw.cmd spring-boot:run

# 3) transfer-service (RabbitMQ + Mailpit + auth para e-mail)
cd ..\transfer-service
..\mvnw.cmd spring-boot:run

# 4) api-gateway
cd ..\api-gateway
..\mvnw.cmd spring-boot:run
```

Swagger do gateway: `http://localhost:8080/swagger-ui.html`

## API (via gateway)

Base: `http://localhost:8080`

### Públicas (sem JWT)

| Método | Path | Descrição |
|--------|------|-----------|
| `POST` | `/auth/register` | Cria usuário + conta padrão |
| `POST` | `/auth/login` | Retorna `token` (JWT) + `refreshToken` |
| `POST` | `/auth/refresh` | Renova JWT com rotação do refresh token |
| `GET` | `/actuator/health` | Health do gateway |

### Protegidas (`Authorization: Bearer <token>`)

O gateway valida o JWT e injeta `X-User-Id` e `X-User-Role`. **Não** envie esses headers manualmente no fluxo normal.

| Método | Path | Descrição |
|--------|------|-----------|
| `GET` | `/auth/me` | Usuário autenticado |
| `POST` | `/auth/logout` | Revoga todos os refresh tokens ativos (logout global) |
| `POST` | `/accounts` | Abrir conta |
| `GET` | `/accounts/{id}` | Detalhe da conta |
| `GET` | `/accounts/{id}/balance` | Saldo |
| `GET` | `/accounts/{id}/statement` | Extrato (lançamentos do ledger) |
| `POST` | `/transfers` | Criar transferência (`Idempotency-Key` obrigatório) |
| `GET` | `/transfers/{id}` | Consultar transferência |

### Fluxo rápido

1. **Registrar** — `POST /auth/register`  
   `{ "email": "a@b.com", "password": "123456" }`  
   Resposta inclui `accountId`.

2. **Login** — `POST /auth/login` (mesmo body)  
   Copiar `token` e `refreshToken`.

3. **Transferir** — `POST /transfers`  
   Headers: `Authorization: Bearer <token>`, `Idempotency-Key: <uuid>`  
   Body: `{ "sourceAccountId": "...", "destinationAccountId": "...", "amount": 50.00 }`  
   Resposta inicial: `status: PENDING`. Consulte `GET /transfers/{id}` até `COMPLETED` ou `FAILED`.

4. **Renovar token** — `POST /auth/refresh`  
   `{ "refreshToken": "<refreshToken>" }`

5. **Logout global** — `POST /auth/logout` (com JWT)  
   Invalida todos os refresh tokens; o access token segue válido até expirar.

6. **E-mail** — conferir em `http://localhost:8025` (Mailpit).

## Testes

```powershell
cd C:\Projects\BankFlow
.\mvnw.cmd test
```

Por módulo:

```powershell
.\mvnw.cmd -pl auth-service,account-service,transfer-service,api-gateway test
```

Os testes usam mocks (`MockMvc`, Mockito) e **não** exigem Docker em execução.

## CI

Workflow em `.github/workflows/ci.yml`: a cada push/PR na `main`, executa `./mvnw -B test` com JDK 21.

## Estrutura do repositório

```text
bankflow/
├── .github/workflows/   # CI
├── api-gateway/
├── auth-service/
├── account-service/
├── transfer-service/
├── docker/postgres/     # init dos databases
├── docker-compose.yml
├── pom.xml              # parent multi-módulo
└── mvnw / mvnw.cmd
```

## Status

**Implementado**

- Gateway com JWT, rate limit e roteamento
- Auth: register, login, refresh token (rotação), logout global, `/me`, API interna protegida por API key
- Contas: CRUD essencial, saldo, extrato (`ledger_entries`), ownership via `X-User-Id`
- Transferências: idempotência, validação de contas, RabbitMQ, settlement, e-mail, `audit_transfer_logs`
- Observabilidade básica: MDC (`requestId`, `eventId`, `transferId`)

**Pendente / roadmap**

- Dockerfiles por serviço e CD (deploy automatizado)


