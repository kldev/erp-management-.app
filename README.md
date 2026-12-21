# ERP

**Purchasing, stock, sales and invoices of a small trading company, in one system.**
Receiving a purchase raises the stock, a customer order lowers it at once, and an invoice takes its lines from the
order, so nobody types the same data twice.

> **Status: accounts.** People sign in, and an administrator manages accounts and roles. Catalog, stock and orders come
> next. This page describes the solution being built.

## The flow

```mermaid
flowchart LR
  supplier["Supplier"] --> po["Purchase order"]
  po -->|"receipt: stock goes up"| stock["Stock"]
  stock -->|"order: stock goes down"| order["Customer order"]
  order --> invoice["Invoice"]
  invoice --> paid["Payment"]
  stock -.->|"low stock: time to buy"| po
```

The first version covers domestic trade in PLN. Trade within the EU comes next: documents in EUR, VAT by the country
of delivery, checks of EU VAT numbers.

## Rules worth a look

- **Stock never goes below zero**, also when many orders for the same product arrive at once.
- **Every change of stock is a movement** with a reason and a document, and the movements add up to the stock.
- **An order has at most one active invoice**, and a sent invoice gets its number without gaps in the year.
- **The author of a large purchase does not approve it.** This applies to administrators too.
- **A document keeps its prices and buyer details**, whatever changes later in the catalog.

## Architecture

```mermaid
flowchart LR
  browser["Browser"] --> front["TanStack Start"]
  front -->|"REST, session cookie"| api["Spring Boot"]
  api --> domain["Domain: plain Java"]
  api -->|"JPA, read-only user"| views[("Views")]
  api -->|"JDBC, execute-only user"| procs[("Procedures")]
  views --> tables[("Tables")]
  procs --> tables
```

- **The domain decides.** Business rules are plain Java, without Spring, JPA or SQL, so they are tested without a database.
- **Procedures write.** The application calls them over JDBC in short transactions. They guard what only the database
  can settle between concurrent requests: versions, stock and uniqueness.
- **JPA reads, only from views.** Each view fits a screen, without lazy loading and N+1 queries.
- **Two HikariCP pools with separate database users.** One may only read views, the other may only call procedures.
  How the users, privileges and `security definer` work: [database users](infrastructure/postgres/README.md).
- **Closed by default.** Every endpoint says who may call it, and a test fails when one does not. Roles are read with each
  request, so a role taken away stops working at once.
- **Every change has an author.** Database triggers record who changed what, from which value to which.
- **Onion inside each module.** Web and database adapters depend on the use cases, the use cases on the domain, never the
  other way. A test guards it.
- **Modules own their tables.** Catalog, tax, stock, sales, invoicing, purchasing and accounts use each other only
  through what a module exposes.

## Stack

| Area | Choice |
|---|---|
| Backend | Java 25, Spring Boot 4, Spring Security |
| Data | PostgreSQL 18, Flyway, JDBC, JPA, HikariCP |
| Frontend | TanStack Start, React 19, shadcn/ui |
| Tests | JUnit, ArchUnit, Testcontainers, Playwright, k6 |

## Run it

You need Java 25 and Docker. The commands are for PowerShell 7.

```powershell
./infrastructure/start.ps1 -InitEnv   # once: creates infrastructure/.env with local passwords
./infrastructure/start.ps1            # PostgreSQL on port 7499 and its users
cd erp.api
./mvnw.cmd spring-boot:run            # applies migrations and starts on port 8080
```

<http://127.0.0.1:8080/actuator/health/readiness> answers `{"status":"UP"}` when both database users can connect.

The first start creates an administrator: `admin@local.io` with the password `erp512`. Sign in and see who you are:

```powershell
$api = 'http://127.0.0.1:8080/api'
$own = @{ 'Sec-Fetch-Site' = 'same-origin' }   # a browser adds it, changes from foreign pages are refused
$body = @{ email = 'admin@local.io'; password = 'erp512' } | ConvertTo-Json
$signIn = Invoke-WebRequest "$api/auth/sign-in" -Method Post -Headers $own -ContentType application/json -Body $body
$cookie = "$($signIn.Headers['Set-Cookie'])".Split(';')[0]
Invoke-RestMethod "$api/auth/me" -Headers @{ Cookie = $cookie }
```

These credentials are for local work only. Elsewhere set `ERP_ADMIN_EMAIL`, `ERP_ADMIN_PASSWORD`, `ERP_PUBLIC_ORIGIN` and
`ERP_PASSWORD_MIN_LENGTH=12`. All endpoints are described in [`erp.api/openapi.json`](erp.api/openapi.json).

In bash use `./infrastructure/start.sh --init-env`, `./infrastructure/start.sh` and `./mvnw`. Both scripts can also show
the state and the log, stop the database or remove it with all data: see `Get-Help ./infrastructure/start.ps1 -Full` or
`./infrastructure/start.sh --help`.

## Tests

```powershell
cd erp.api
./mvnw.cmd test             # seconds, without Docker: domain rules, architecture, SQL in the sources
./mvnw.cmd verify           # everything, on a real PostgreSQL in a container
./mvnw.cmd spotless:apply   # formats the code
```

The architecture checks also run on deliberately broken code, so a check that finds nothing fails.

## License

[MIT](LICENSE)
