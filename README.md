# TradeHub Starter

TradeHub Starter is a Java backend portfolio project for managing a product catalog, inventory and customer orders. It demonstrates REST API design, transactional business logic, database migrations, authentication, authorization and automated testing in a single Spring Boot application.

## Features

- **Product management:** CRUD operations, unique product names and SKUs, input validation and paginated queries.
- **Order management:** create, retrieve, pay and cancel orders; calculate the total price and manage stock automatically. Payment is a status transition, not a payment gateway integration.
- **Data consistency:** transactions, rollback, pessimistic locking for stock updates and optimistic locking for concurrent modifications.
- **Security:** user registration, BCrypt password hashing, stateless JWT authentication, role-based access and order ownership checks.
- **Database management:** versioned Liquibase migrations, constraints, indexes and schema validation.
- **Testing and deployment:** JUnit, Mockito, PostgreSQL integration tests, Docker Compose and a multi-stage Docker build.

## Tech Stack

| Technology | Purpose |
| --- | --- |
| Java 21, Spring Boot 4 | Application runtime and framework |
| Spring MVC, Bean Validation | REST API and request validation |
| Spring Data JPA, Hibernate | Persistence and transaction management |
| Spring Security, JWT (HS256), BCrypt | Authentication and authorization |
| PostgreSQL 18, Liquibase | Relational database and schema migrations |
| JUnit Jupiter, Mockito, MockMvc | Unit and integration testing |
| Maven, Docker, Docker Compose | Build and local deployment |

## Architecture

The application uses a layered monolithic architecture:

```text
HTTP Client
    |
Spring Security Filter Chain
    |
REST Controller (DTOs, validation)
    |
Service (business rules, transactions)
    |
Repository (Spring Data JPA)
    |
PostgreSQL (Liquibase-managed schema)
```

Entities are mapped to response DTOs rather than exposed directly. A global exception handler provides structured responses for common application errors. Entity graphs and fetch joins are used for selected order queries to address N+1 queries.

Order creation reduces available stock and persists the order in one transaction. Only pending orders can be paid or cancelled; cancellation restores stock. Database locking and version fields protect selected concurrent operations.

## Getting Started

### Prerequisites

- Docker Desktop, or Docker Engine with Docker Compose v2
- A local copy of this repository
- Internet access for the initial image and Maven dependency downloads

A local Java or Maven installation is not required for the Docker-based application build.

### 1. Configure environment variables

From the repository root, create a `.env` file next to `compose.yaml`:

```dotenv
DB_PASSWORD=your_local_database_password
JWT_SECRET=your_generated_base64_secret
```

Replace both placeholders. The JWT secret must be a Base64-encoded cryptographically random key of at least 32 bytes. For example, generate one locally using PowerShell:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
$rng.Dispose()
```

Copy the generated value into `.env`. Do not commit real secrets. The `.env` file is excluded from Git and the Docker build context. On an existing database volume, changing `DB_PASSWORD` does not automatically change the PostgreSQL user's password.

### 2. Build and start

From the TradeHub repository root:

```bash
docker compose up -d --build
```

Compose builds the application image, starts PostgreSQL, waits for its health check and starts the application. Liquibase applies the database migrations during application startup. Allow the application to finish starting before sending requests.

| Service | Host address |
| --- | --- |
| REST API | `http://localhost:8080` |
| PostgreSQL | `localhost:5436` (database: `tradehub_docker`, user: `postgres`) |

The application connects to PostgreSQL internally using `postgres:5432`. Both published ports are bound to the local loopback interface.

### 3. Verify and stop

```bash
docker compose ps
docker compose logs --tail=100 app
curl -i http://localhost:8080/api/products
```

On Windows PowerShell, use `curl.exe` instead of `curl` if necessary. The product list should return HTTP 200 once startup has completed. A fresh database may have no products.

Stop the stack with:

```bash
docker compose down
```

The named volume preserves PostgreSQL data. **Do not use `docker compose down -v` unless you intend to delete the project's database volume and its data.** PostgreSQL 18 uses a separate volume mounted at `/var/lib/postgresql`.

The Dockerfile uses a Maven/JDK build stage, a Java 21 JRE runtime stage, a BuildKit Maven cache mount and a non-root runtime UID/GID (10001).

## REST API

| Method | Endpoint | Access | Success status |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Public | 201 |
| POST | `/api/auth/login` | Public | 200 |
| GET | `/api/products` | Public | 200 |
| GET | `/api/products/{id}` | Public | 200 |
| POST | `/api/products` | ADMIN | 201 |
| PUT | `/api/products/{id}` | ADMIN | 200 |
| DELETE | `/api/products/{id}` | ADMIN | 204 |
| POST | `/api/orders` | CUSTOMER | 201 |
| GET | `/api/orders` | ADMIN / CUSTOMER (own) | 200 |
| GET | `/api/orders/{id}` | ADMIN / CUSTOMER (own) | 200 |
| PATCH | `/api/orders/{id}/pay` | ADMIN | 200 |
| PATCH | `/api/orders/{id}/cancel` | ADMIN / CUSTOMER (own) | 200 |

### Example workflow

Use Postman or another HTTP client with base URL `http://localhost:8080`.

**Register a customer** — `POST /api/auth/register`, with `Content-Type: application/json`:

```json
{
  "username": "demo-customer",
  "password": "LocalDemoPassword123!"
}
```

**Log in** — `POST /api/auth/login`, using the same JSON body. The response includes `accessToken`, `tokenType` and `expiresIn`. Access tokens have a configured lifetime of 900 seconds.

**List products** — `GET /api/products?page=0&size=10` (no token required).

**List your orders** — `GET /api/orders` with this header:

```http
Authorization: Bearer <accessToken>
```

**Create an order** — `POST /api/orders` with a customer token and JSON content type:

```json
{
  "productId": 1,
  "quantity": 2
}
```

Use the ID of an existing product with sufficient stock. Product creation requires an ADMIN account. Registration always creates a CUSTOMER. For an isolated local demo only, an operator can register a separate account, then assign the ADMIN role directly in the local database and log in again to obtain a new token:

```bash
docker compose exec postgres psql -U postgres -d tradehub_docker
```

```sql
-- Use only in the local demo database, after registering demo-admin.
UPDATE users SET role = 'ADMIN' WHERE username = 'demo-admin';
```

Exit psql with `\q`. This manual provisioning step is not a production administration workflow.

Common error statuses include 400 for invalid input, 401 for missing or invalid authentication, 403 for insufficient permissions, 404 for unavailable resources (including another customer's order), and 409 for business or data conflicts.

## Security

- Passwords are stored as BCrypt hashes; registration does not accept a privileged role from the client.
- JWT access tokens use HS256 signatures, issuer validation and expiration checks.
- Sessions are stateless. Protected endpoints require a Bearer token.
- Customers can access and cancel only their own orders. Administrators can access all orders and manage products and payment status.
- Endpoints not explicitly permitted are denied by default.

## Database Migrations

Liquibase manages the schema through `src/main/resources/db/changelog/db.changelog-master.yaml`. Hibernate uses `ddl-auto=validate` rather than automatic schema updates.

Migrations cover product and order tables, user accounts, foreign keys, unique and check constraints, indexes, order status backfill and optimistic-lock version columns. A fresh PostgreSQL 18 Docker database recorded 37 changesets in the default configuration (excluding the development-only seed changeset).

## Testing

The suite includes domain unit tests, Mockito service tests, real PostgreSQL integration tests, MockMvc API/security tests and Liquibase migration regression tests. Scenarios include stock validation, transaction rollback, competing order requests, concurrent pay/cancel requests, JWT validation, ownership enforcement, fresh installation and a synthetic schema upgrade.

**Last recorded full Maven test run (2026-12-02):**

```text
Tests run: 47, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

This is a historical local test result, not a CI badge or a code coverage measurement. The full suite was not rerun after the Docker changes.

### Run the tests locally

The existing test suite requires Java 21 and a separate local PostgreSQL instance on port 5432, using the `postgres` user. Prepare dedicated test databases: `tradehub_integration_test`, `tradehub_fresh_v38_test` (initially empty for a fresh-install check), and `tradehub_upgrade_test`. Review the test configuration and hard-coded database references before running. Do not point tests at a production or valuable development database.

Set the test database password in your shell and run the Maven wrapper. Example for Windows PowerShell:

```powershell
$env:DB_PASSWORD = 'your_test_database_password'
.\mvnw.cmd clean test "-Dspring.profiles.active=test"
```

On Linux/macOS, the equivalent is `./mvnw clean test -Dspring.profiles.active=test` after exporting `DB_PASSWORD`. The Docker application database on port 5436 is not an automatic substitute for these test databases.

## Known Limitations

This is a learning and portfolio project, not a production-ready commerce platform.

- Payment is simulated through order status; no external payment provider is integrated.
- Refresh tokens, token revocation, key rotation, rate limiting and production HTTPS deployment are not implemented. Changed roles or disabled accounts may retain access through previously issued tokens until expiry.
- CI/CD and Testcontainers are not integrated; test database setup is manual. No coverage, load-testing or comprehensive concurrency guarantee is claimed.
- Legacy orders may have a nullable owner; new orders require an owner. The tested schema upgrade is synthetic, not a production data migration.
- A clean installation on a second machine has not yet been verified.
