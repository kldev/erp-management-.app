# Measurements

This folder has k6 scenarios for the [demo](../README.md#try-it) with a [large database](../DEVELOPMENT.md#a-large-database):
100,000 invoices and 500,000 products. The people and their work are made up, so the numbers compare versions and settings of this
program on one computer. They do not say how large a company it would serve.

| Container | Processors | Memory |
|---|---|---|
| PostgreSQL | 4 | 2 GB |
| API | 2 | 1 GB |
| Front end | 2 | 256 MB |
| Stand-ins for outside services | 2 | 512 MB |

## Results

Measured on 2026-12-22 on an AMD Ryzen 7 9700X, for 60 seconds each, with k6 on the same computer:

| Scenario | Result |
|---|---|
| **An ordinary day**: 100 people of every role read, search, sell and invoice, with about 2 seconds between steps | 53 answers a second without errors. 95% of reads within 62 ms, writes within 7 ms, reports within 436 ms. The database used 0.8 of its 4 processors |
| **The same goods**: 100 sellers order the same five products at once | 10,676 orders accepted and 11,247 refused, because the goods had run out. 95% of the accepted ones within 5 ms. The stock was never below zero and equal to its movements |
| **Too many**: 1000 requests a second more join an ordinary day for 18 seconds | What does not fit gets 503 at once, within 11 ms. Afterwards everything is as fast as before, without a restart |

After each measurement a query checks the data: the stock, the numbers of documents and the invoices of each order.

## Connections and threads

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

## Measure it yourself

```powershell
./showcase/start.ps1 -Clean           # REMOVES the data of the demo, because a measurement needs the large database
./showcase/start.ps1 -Perf            # about a minute, when the images are ready
./erp.load/run.ps1                    # an ordinary day; same-goods and too-many are the other scenarios
```

`DB_READ_POOL_SIZE`, `DB_WRITE_POOL_SIZE` and `VIRTUAL_THREADS`, set as environment variables before `start.ps1 -Perf`, change the settings
compared above. In bash use `start.sh` with `--clean` and `--perf`, and `run.sh`.
