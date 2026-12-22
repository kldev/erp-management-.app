# Development

This runs the code from the sources, to change it. To only see the system, use the [demo](README.md#try-it).

You need Docker. The commands are for PowerShell 7. A change in the front end shows at once.

```powershell
./infrastructure/start.ps1 -InitEnv   # once: creates infrastructure/.env with local passwords
./infrastructure/start.ps1 -Dev       # the database, the API and the front end; the first start downloads what it needs
./infrastructure/start.ps1 -Seed      # sample people for each role, customers, suppliers, products with stock, orders, invoices, and purchases; safe to run again
```

Open <http://localhost:3000> and sign in as `admin@local.io` with the password `erp512`. The development server fills them in
for you. Use `localhost`, not `127.0.0.1`: the API accepts changes only from this address.

The sample people have the same password, unless `ERP_SEED_PASSWORD` says otherwise: `piotr.wrona@example.com` works in sales,
`ewa.nowak@example.com` in finance, and `zofia.lis@example.com` has to change the password first. The administrator sees all of
them under Accounts. A separate program, [`erp.seed`](erp.seed), adds them through the same procedures as the API, on behalf of
a system account that nobody can sign in to. Only the purchases are made by the sample people, because a large one needs
somebody else than its author to approve it. All sample data is made up, also the tax numbers, which only have
a correct format. One sale goes to a company in Berlin without VAT and still needs its evidence, and one to a company in
Brussels, whose number is not valid. Three of the documents are in EUR. When the API has no exchange rate for today yet, they are
skipped, and the next run adds them.

The first start creates this administrator. The credentials are for local work only. Elsewhere set `ERP_ADMIN_EMAIL`,
`ERP_ADMIN_PASSWORD`, `ERP_PUBLIC_ORIGIN` and `ERP_PASSWORD_MIN_LENGTH=12`.

In bash use `./infrastructure/start.sh` with `--init-env`, `--dev`, `--seed` and `--perf`. Both scripts can also show the state
and the logs, stop everything or remove it with all data: see `Get-Help ./infrastructure/start.ps1 -Full` or
`./infrastructure/start.sh --help`.

## Without containers for the code

You also need Java 25 and Node 24. Only the database runs in Docker.

```powershell
./infrastructure/start.ps1            # PostgreSQL on port 7499 and its users
cd erp.api
./mvnw.cmd spring-boot:run            # applies migrations and starts on port 8080
```

```powershell
cd erp.web                            # in another terminal
corepack enable                       # once: provides Yarn in the right version
yarn install
yarn dev                              # http://localhost:3000
```

```powershell
cd erp.seed                           # sample data, after the API has started once
./mvnw.cmd package -DskipTests
java -jar target/erp-seed.jar         # reads infrastructure/.env, needs ERP_SEED_PASSWORD there
```

<http://127.0.0.1:8080/actuator/health/readiness> answers `{"status":"UP"}` when both database users can connect. All endpoints
are described in [`erp.api/openapi.json`](erp.api/openapi.json), and the front end generates its client from this file.

## A large database

[`erp.perf`](erp.perf), written in Kotlin, fills a separate database with made-up data for measuring performance: 500,000
products, 100,000 orders, 100,000 invoices, 40,000 purchases, 20,000 customers, 5,000 suppliers and 50 people, with over a
million stock movements and the whole history of changes. It writes with `COPY`, past the procedures, but keeps their rules: the
stock equals its movements, the totals equal the lines, and the numbers have no gaps. It takes about a minute and 1.6 GB of disk.

```powershell
./infrastructure/start.ps1 -Perf      # after -Dev: REPLACES the whole local database, all data in it is lost
```

The administrator stays the same, and the other people, `user02@example.com` and so on, have the password `ERP_SEED_PASSWORD`. To go
back to a small database, run the script with `-Clean`, `-Dev` and `-Seed`.

With another size the program can also run without a container. It then fills the database `erp_perf`, which must exist and be
empty, and which an API with `DB_NAME=erp_perf` can use. **Without `ERP_VIES_URL` such an API would ask the real VIES about made-up
numbers.**

```powershell
cd infrastructure
docker compose run --rm -e DB_NAME=erp_perf db-roles
cd ../erp.perf
./mvnw.cmd package -DskipTests
java -jar target/erp-perf.jar --invoices=1000000   # --help shows all options
```

## Outside services

[`fakes`](fakes) is a separate program that stands in for services of other companies. It answers like the exchange
rates of the National Bank of Poland and like VIES, which checks EU VAT numbers, in the same formats. **Its rates and checks are
made up and have no value for taxes.** A VAT number that ends with 6 is not valid, and every other one is.
`start.ps1 -Dev` runs it on port 8090, and `./mvnw.cmd spring-boot:run` in `fakes` does the same without a container.
The API in a container asks it. Started any other way, it asks the real <https://api.nbp.pl> and the real VIES, unless
`ERP_NBP_URL` and `ERP_VIES_URL` say otherwise. Both services can also fail on request, each on its own, until they get `ok`.
The modes are `slow`, `error` and `no_answer`, with `no_data` for the bank and `unavailable` for VIES at `/control/vies`:

```powershell
Invoke-RestMethod http://localhost:8090/control/nbp -Method Put -ContentType application/json -Body '{"mode":"error"}'
```

## Tests

```powershell
cd erp.api
./mvnw.cmd test                       # seconds, without Docker: domain rules, architecture, SQL in the sources
./mvnw.cmd verify                     # everything, on a real PostgreSQL in a container
./mvnw.cmd spotless:apply             # formats the code
```

```powershell
cd erp.seed
./mvnw.cmd verify                     # the sample data, on a real PostgreSQL with the migrations of the API
```

```powershell
cd erp.perf
./mvnw.cmd verify                     # a small version of the large database: its sums, stock, numbers and history
```

```powershell
cd fakes
./mvnw.cmd verify                     # answers and failures of the made-up services, without Docker
```

```powershell
cd erp.web
yarn check                            # formatting, types, deprecated functions and whether the API client is up to date
yarn test                             # unit tests
yarn playwright install chromium      # once
yarn e2e                              # the screens in a browser, on the real API with an empty database in a container
```

- The architecture checks also run on deliberately broken code, so a check that finds nothing fails.
- The tests of the screens cover every role, work without a mouse, accessibility and a 360 px wide phone. They need Java 25
  and Docker, and do not touch local data.
