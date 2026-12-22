# ERP

**Reads go through views, writes go through procedures, and PostgreSQL itself keeps them apart.**

A small ERP (purchasing, stock, sales, invoices) that shows this idea on a whole application and not on one table. It has
23 views, 60 procedures and two connection pools, each with its own database user. One user may only `SELECT` from views, and the
other may only `EXECUTE` procedures. Neither of them can touch a table.

![Java 25](https://img.shields.io/badge/Java-25-437291)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL 18](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)
![TanStack Start](https://img.shields.io/badge/TanStack-Start-0B5C55)
![License: MIT](https://img.shields.io/badge/License-MIT-lightgrey)

## The idea

```mermaid
flowchart LR
  request["Request"] --> usecase["Use case"]
  usecase --> domain["Domain<br/>plain Java"]
  usecase -->|"JPA · pool erp-read"| views[("Views")]
  usecase -->|"JDBC · pool erp-write"| procs[("Procedures")]
  views -->|"SELECT"| tables[("Tables")]
  procs -->|"INSERT · UPDATE · DELETE"| tables
```

**A read** is a JPA entity on a view made for one screen. No lazy loading, no N+1 queries, and no `save`, because the repository does
not have it:

```java
@Transactional(readOnly = true)
interface ProductStockView extends Repository<ProductStockRow, UUID> {
    List<ProductStockRow> findByProductIdIn(Collection<UUID> productIds);
}
```

**A write** is decided in the domain, and then one short transaction calls a procedure:

```java
db.sql("call app.stock_adjust(?, ?, ?, ?)")
        .params(movementId, productId, adjustment.change(), adjustment.reason())
        .update();
```

**The procedure** settles only what the domain cannot know: what other people are doing at the same moment.

```sql
update app.stock_items
   set quantity = quantity + p_change
 where product_id = p_product_id and quantity + p_change >= 0
returning quantity into total;

if not found then
    raise exception 'Not enough stock of product %', p_product_id using errcode = 'ER003';
end if;
```

The code of the error becomes an ordinary refusal with a stable name, `stock.not_enough`, and not an error 500.

| Who | Decides |
|---|---|
| Domain, plain Java | the rules: prices, VAT, statuses, who may approve. Tested without a database |
| Procedure | versions, locks, stock, document numbers, uniqueness |
| Database user | that nothing goes around the two above |

What it gives:

- **An injected query can do much less.** The user for reading cannot write anything, and the one for writing can only call
  procedures, with their checks.
- **Every change has an author.** The person is set for the transaction, and a procedure fails without one. Triggers record who
  changed what, from which value to which.
- **Each side has its own limits.** A query may take 10 seconds, a write 5, and waiting for a lock 2. The two pools are sized
  separately.

What it costs: two pools to size, rules in two languages, and a migration for most new screens.

Users, privileges and `security definer` in detail: [database users](infrastructure/postgres/README.md).

## On the screens

| | |
|---|---|
| <img src="screenshots/movements.png" alt="Product page with the stock and the list of its movements" /> | <img src="screenshots/new-order.png" alt="New order in EUR with a line marked as out of stock" /> |
| **One procedure writes both** the stock and its movement, so they always add up. A trigger refuses to change a movement, even for the owner of the tables. | **The preview only reads.** The server counts the prices with the same domain code as when saving. The stock here is a hint. The procedure decides, with the rows locked in the same order for everybody. |
| <img src="screenshots/invoice-eu.png" alt="Sent invoice with a number, 0% VAT and missing evidence of export" /> | <img src="screenshots/home.png" alt="Home page with tiles that count what waits" /> |
| **The number is given in the transaction that sends the invoice**, so a failed one leaves no gap. Later a trigger lets only the status change. | **Nine numbers from views.** The products low on stock come from a small table kept by triggers, so 500,000 products are not counted on each visit. |

[All screens, the flow of documents and the business rules](screenshots/README.md)

## Try it

You need only Docker. One command builds the images and starts everything with sample data:

```powershell
./showcase/start.ps1                  # PowerShell 7
```

```bash
./showcase/start.sh                   # bash
```

Open <http://localhost:3200> and sign in as `admin@local.io` with the password `erp512`. Running it again changes nothing in the
data. `-Clean`, or `--clean` in bash, removes the demo together with its data. It is a demo for one computer, with passwords that
everybody knows, and not a setup for a company.

## Checked, not promised

- **Privileges**: a test reads them from the database, so a new view or procedure is covered at once. Another one looks for
  `INSERT`, `UPDATE` and `DELETE` in the Java code.
- **Borders**: ArchUnit guards the onion inside each module and the borders between modules. A procedure may change only the tables
  of its own module.
- **Races**: twenty people take the last ten pieces at once. Ten get them, ten are refused, and the stock is zero.
- **The checks themselves** also run on deliberately broken code, so a check that finds nothing fails.
- **Load**: 100 made-up people on a database with 100,000 invoices, in containers with fixed limits. 95% of reads within 62 ms and
  of writes within 7 ms. Pools of 5 and 5 connections did more work than 20 and 10: [measurements](erp.load/README.md).

About 1,600 tests of the API, on a real PostgreSQL where they need one, and 386 in a browser.

## Stack

| Area | Choice |
|---|---|
| Backend | Java 25 with virtual threads, Spring Boot 4, Spring Security |
| Data | PostgreSQL 18, Flyway, JDBC, JPA, HikariCP |
| Front end | TanStack Start, React 19, shadcn/ui. The browser never calls the API, only the server of the front end does |
| Tests | JUnit, ArchUnit, Testcontainers, Playwright, k6 |

## More

| Page | What is in it |
|---|---|
| [Database users](infrastructure/postgres/README.md) | the three users, their privileges and `security definer` |
| [Measurements](erp.load/README.md) | k6 scenarios, results, sizes of pools, virtual and platform threads |
| [What the system does](screenshots/README.md) | the flow, the rules and 20 screens |
| [Development](DEVELOPMENT.md) | running from the sources, a large database, outside services, tests |

The code: [`erp.api`](erp.api) is the application with its [migrations](erp.api/src/main/resources/db/migration),
[`erp.web`](erp.web) the front end, [`erp.seed`](erp.seed) and [`erp.perf`](erp.perf) the sample and the large data,
[`erp.load`](erp.load) the measurements, and [`fakes`](fakes) the stand-ins for outside services.

## License

[MIT](LICENSE)
