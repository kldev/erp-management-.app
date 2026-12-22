# ERP

**Purchasing, stock, sales and invoices of a small trading company, in one system.**
Receiving a purchase raises the stock, a customer order lowers it at once, and an invoice takes its lines from the
order, so nobody types the same data twice.

> **Status: the first version is complete.** People sign in and see the pages their roles allow. Administrators manage
> accounts. The warehouse keeps categories, products with prices and their stock, and sales and purchasing look them up. Sales
> keeps the customers and takes their orders from the stock to the delivery. Finance invoices the orders and services, and
> marks what is paid. Purchasing keeps the suppliers and buys from them, and the warehouse receives the goods into stock. Orders,
> invoices and purchases can be in PLN or in EUR, and companies can get their goods in any EU country. The home page counts what
> waits for each person, and finance has reports of the sales, the stock value and the receivables.

## Try it

You need only Docker. One command builds the images and starts the whole system with sample data:

```powershell
./showcase/start.ps1                  # PowerShell 7
```

```bash
./showcase/start.sh                   # bash
```

Open <http://localhost:3200> and sign in as `admin@local.io` with the password `erp512`. The first start takes a few minutes,
depending on the connection. Running it again changes nothing in the data. `-Stop` stops the demo and keeps the data, and `-Clean`
removes both (`--stop` and `--clean` in bash). It has its own containers, ports and data, apart from those for
[development](#development), and it asks no outside services.

It is a demo for one computer, not a setup for a company. Each container has a fixed limit of processors and memory, so
[measurements](#measurements) can be repeated.

## Screens

| | |
|---|---|
| <img src="screenshots/sign-in.jpg" alt="Sign-in page with a picture of a warehouse" /> | <img src="screenshots/home.png" alt="Home page with tiles that count what waits, and the menu at the side" /> |
| **Sign-in**: every refusal has the same text, so it does not say which accounts exist. | **Home**: each number leads to the list it counts. The tiles and the menu show only what the roles of this person allow. |
| <img src="screenshots/accounts.png" alt="List of accounts with filters above it" /> | <img src="screenshots/account.png" alt="Account page with details, roles, access and signing in" /> |
| **Accounts**: search, filters and the page are in the address, so a link shows the same list. | **Account**: each part saves on its own. When somebody else has changed it first, nothing typed is lost. |
| <img src="screenshots/products.png" alt="List of products with filters above it" /> | <img src="screenshots/product.png" alt="Product page with details and status" /> |
| **Products**: low stock is marked with a word, not only a colour, and has its own filter. | **Product**: the details, the stock and the status save on their own, and none of them takes what is typed in another. |
| <img src="screenshots/movements.png" alt="Product page of a person from sales, with the stock and its movements" /> | <img src="screenshots/adjustment.png" alt="Window with a change of the stock and its reason" /> |
| **Movements**: each change of the stock with its author and its document or reason. People who may only read see the same without the form. | **Adjustment**: a person types the difference and sees the result before saving. |
| <img src="screenshots/purchases.png" alt="List of purchases with a tab for each status" /> | <img src="screenshots/purchase.png" alt="Page of a submitted purchase in EUR with its total in PLN, which its author cannot approve" /> |
| **Purchases**: each status has its own tab, so it is clear what waits for approval or for the goods. | **Purchase**: the author of a large one cannot approve it, and the page says so instead of showing a button that would fail. In EUR the total in PLN decides. |
| <img src="screenshots/customers.png" alt="List of customers with their tax numbers and filters above it" /> | <img src="screenshots/customer.png" alt="Customer page with a button next to the details, the address, the e-mail and the phone" /> |
| **Customers**: the search finds a tax number typed with spaces, dashes or the country prefix. | **Customer**: each change has its own window and sends only its part. Two customers never share a tax number. |
| <img src="screenshots/new-order.png" alt="New order in EUR with two products, one of them marked as missing in stock, and the exchange rate above the total" /> | <img src="screenshots/order.png" alt="Order page with the delivery, the status and the products with their prices" /> |
| **New order**: the server counts the prices, also in EUR, and a line above the stock is marked before anybody tries to save it. | **Order**: only the moves that fit the status are offered. The prices stay as they were when it was created. |
| <img src="screenshots/invoices.png" alt="List of invoices with a tab for each status" /> | <img src="screenshots/invoice.png" alt="Invoice page in EUR with the buyer, the exchange rate, the lines and a summary with the VAT in PLN" /> |
| **Invoices**: a draft has no number yet, and an overdue invoice is marked with a word, not only a colour. | **Invoice**: VAT is rounded on each line, and the totals are sums of the lines. In EUR the VAT is also in PLN. Once sent, only the status can change. |
| <img src="screenshots/invoice-eu-draft.png" alt="Draft invoice for a company in Belgium, whose EU VAT number is not valid, with Polish VAT" /> | <img src="screenshots/invoice-eu.png" alt="Sent invoice for a company in Germany with 0% VAT and a warning that evidence of export is missing" /> |
| **Draft for the EU**: the VAT number is checked in the background, and the page shows with which VAT the invoice will be sent. | **Sale to the EU**: with a valid number the goods have 0% VAT, and the page reminds that a document must prove they left Poland. |
| <img src="screenshots/sales-report.png" alt="Report of the sales in two months, with bars, the largest customers and the largest products" /> | <img src="screenshots/receivables.png" alt="Report of the receivables by the days after the due date, with a row for each customer" /> |
| **Sales report**: both tables always add up to the net sales, and an invoice in EUR counts at its own exchange rate. The period is in the address. | **Receivables**: who has to pay and how late, starting with the largest overdue amount. |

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

Documents are in PLN or in EUR. Companies can get their goods in any EU country, and private persons in Poland. The goods are always
sold from Poland, with Polish VAT or, for a company in another EU country, with 0%.

## Rules worth a look

- **Stock never goes below zero**, also when many orders for the same product arrive at once.
- **An order sent twice is one order.** After a lost answer it can be sent again, and the goods leave the stock once.
- **Every change of stock is a movement** with a reason or a document, and the movements add up to the stock.
- **An order has at most one active invoice**, and a sent invoice gets its number without gaps in the year.
- **The author of a large purchase does not approve it.** This applies to administrators too.
- **A document keeps its prices and buyer details**, whatever changes later in the catalog.
- **A document in EUR keeps its exchange rate**: the last one that the National Bank of Poland published before its day. Without
  a rate for today it waits, and an older one is never used instead. Documents in PLN work as usual.
- **0% VAT needs a VAT number that is valid on the day of the invoice.** The number is checked in VIES in the background. When VIES
  does not answer, orders and shipping go on, and only sending the invoice waits. Sales may also confirm the number by hand, with
  a note that stays on the invoice.
- **Each sale with 0% VAT needs evidence that the goods left Poland.** Invoices without it have their own list.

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
- **The browser never calls the API.** It calls small functions of the front-end server, and those call the API. The session
  key stays in an `HttpOnly` cookie, and calls from foreign pages are refused twice.
- **Two HikariCP pools with separate database users.** One may only read views, the other may only call procedures.
  How the users, privileges and `security definer` work: [database users](infrastructure/postgres/README.md).
- **Closed by default.** Every endpoint says who may call it, and a test fails when one does not. Roles are read with each
  request, so a role taken away stops working at once.
- **Every change has an author.** Database triggers record who changed what, from which value to which.
- **Onion inside each module.** Web and database adapters depend on the use cases, the use cases on the domain, never the
  other way. A test guards it.
- **Modules own their tables.** Catalog, tax, stock, sales, invoicing, purchasing and accounts use each other only
  through what a module exposes. Reports own nothing and only read.

## Stack

| Area | Choice |
|---|---|
| Backend | Java 25, Spring Boot 4, Spring Security |
| Data | PostgreSQL 18, Flyway, JDBC, JPA, HikariCP |
| Frontend | TanStack Start, React 19, shadcn/ui |
| Tests | JUnit, ArchUnit, Testcontainers, Playwright, k6 |

## Measurements

[`erp.load`](erp.load) has k6 scenarios for the demo with a [large database](#a-large-database): 100,000 invoices and 500,000
products. The people and their work are made up, so the numbers compare versions and settings of this program on one computer. They do
not say how large a company it would serve.

| Container | Processors | Memory |
|---|---|---|
| PostgreSQL | 4 | 2 GB |
| API | 2 | 1 GB |
| Front end | 2 | 256 MB |
| Stand-ins for outside services | 2 | 512 MB |

Measured on 2026-12-22 on an AMD Ryzen 7 9700X, for 60 seconds each, with k6 on the same computer:

| Scenario | Result |
|---|---|
| **An ordinary day**: 100 people of every role read, search, sell and invoice, with about 2 seconds between steps | 53 answers a second without errors. 95% of reads within 62 ms, writes within 7 ms, reports within 436 ms. The database used 0.8 of its 4 processors |
| **The same goods**: 100 sellers order the same five products at once | 10,676 orders accepted and 11,247 refused, because the goods had run out. 95% of the accepted ones within 5 ms. The stock was never below zero and equal to its movements |
| **Too many**: 1000 requests a second more join an ordinary day for 18 seconds | What does not fit gets 503 at once, within 11 ms. Afterwards everything is as fast as before, without a restart |

After each measurement a query checks the data: the stock, the numbers of documents and the invoices of each order.

**More connections did not mean more work done.** 64 people without any pause kept all 4 processors of the database busy:

| Connections for reading and writing | Answers a second | Reads, 95% within | Writes, 95% within | Reports, 95% within |
|---|---|---|---|---|
| **5 and 5**, used in the demo | 328 | 375 ms | 713 ms | 771 ms |
| 10 and 10 | 264 | 501 ms | 798 ms | 1.6 s |
| 20 and 10 | 227 | 695 ms | 600 ms | 3.0 s |
| 40 and 20 | 334 | 445 ms | 305 ms | 6.0 s |
| 20 and 10, platform threads | 230 | 658 ms | 651 ms | 3.5 s |

These are averages of two runs of 30 seconds, each from the same copy of the database. Virtual threads make waiting cheap, but they do
not make a busy database faster.

To measure it yourself:

```powershell
./showcase/start.ps1 -Clean           # REMOVES the data of the demo, because a measurement needs the large database
./showcase/start.ps1 -Perf            # about a minute, when the images are ready
./erp.load/run.ps1                    # an ordinary day; same-goods and too-many are the other scenarios
```

`DB_READ_POOL_SIZE`, `DB_WRITE_POOL_SIZE` and `VIRTUAL_THREADS`, set as environment variables before `start.ps1 -Perf`, change the settings
compared above. In bash use `start.sh` with `--clean` and `--perf`, and `run.sh`.

## Development

You need Docker. The commands are for PowerShell 7. The code runs from the sources and reloads after a change in the front end.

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

### Without containers for the code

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

### A large database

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

### Outside services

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

## License

[MIT](LICENSE)
