# What the system does

Purchasing, stock, sales and invoices of a small trading company. Receiving a purchase raises the stock, a customer order lowers it at
once, and an invoice takes its lines from the order. How it is built: [the main page](../README.md).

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

## Screens

All the data on them is made up.

| | |
|---|---|
| <img src="sign-in.jpg" alt="Sign-in page with a picture of a warehouse" /> | <img src="home.png" alt="Home page with tiles that count what waits, and the menu at the side" /> |
| **Sign-in**: every refusal has the same text, so it does not say which accounts exist. | **Home**: each number leads to the list it counts. The tiles and the menu show only what the roles of this person allow. |
| <img src="accounts.png" alt="List of accounts with filters above it" /> | <img src="account.png" alt="Account page with details, roles, access and signing in" /> |
| **Accounts**: search, filters and the page are in the address, so a link shows the same list. | **Account**: each part saves on its own. When somebody else has changed it first, nothing typed is lost. |
| <img src="products.png" alt="List of products with filters above it" /> | <img src="product.png" alt="Product page with details and status" /> |
| **Products**: low stock is marked with a word, not only a colour, and has its own filter. | **Product**: the details, the stock and the status save on their own, and none of them takes what is typed in another. |
| <img src="movements.png" alt="Product page of a person from sales, with the stock and its movements" /> | <img src="adjustment.png" alt="Window with a change of the stock and its reason" /> |
| **Movements**: each change of the stock with its author and its document or reason. People who may only read see the same without the form. | **Adjustment**: a person types the difference and sees the result before saving. |
| <img src="purchases.png" alt="List of purchases with a tab for each status" /> | <img src="purchase.png" alt="Page of a submitted purchase in EUR with its total in PLN, which its author cannot approve" /> |
| **Purchases**: each status has its own tab, so it is clear what waits for approval or for the goods. | **Purchase**: the author of a large one cannot approve it, and the page says so instead of showing a button that would fail. In EUR the total in PLN decides. |
| <img src="customers.png" alt="List of customers with their tax numbers and filters above it" /> | <img src="customer.png" alt="Customer page with a button next to the details, the address, the e-mail and the phone" /> |
| **Customers**: the search finds a tax number typed with spaces, dashes or the country prefix. | **Customer**: each change has its own window and sends only its part. Two customers never share a tax number. |
| <img src="new-order.png" alt="New order in EUR with two products, one of them marked as missing in stock, and the exchange rate above the total" /> | <img src="order.png" alt="Order page with the delivery, the status and the products with their prices" /> |
| **New order**: the server counts the prices, also in EUR, and a line above the stock is marked before anybody tries to save it. | **Order**: only the moves that fit the status are offered. The prices stay as they were when it was created. |
| <img src="invoices.png" alt="List of invoices with a tab for each status" /> | <img src="invoice.png" alt="Invoice page in EUR with the buyer, the exchange rate, the lines and a summary with the VAT in PLN" /> |
| **Invoices**: a draft has no number yet, and an overdue invoice is marked with a word, not only a colour. | **Invoice**: VAT is rounded on each line, and the totals are sums of the lines. In EUR the VAT is also in PLN. Once sent, only the status can change. |
| <img src="invoice-eu-draft.png" alt="Draft invoice for a company in Belgium, whose EU VAT number is not valid, with Polish VAT" /> | <img src="invoice-eu.png" alt="Sent invoice for a company in Germany with 0% VAT and a warning that evidence of export is missing" /> |
| **Draft for the EU**: the VAT number is checked in the background, and the page shows with which VAT the invoice will be sent. | **Sale to the EU**: with a valid number the goods have 0% VAT, and the page reminds that a document must prove they left Poland. |
| <img src="sales-report.png" alt="Report of the sales in two months, with bars, the largest customers and the largest products" /> | <img src="receivables.png" alt="Report of the receivables by the days after the due date, with a row for each customer" /> |
| **Sales report**: both tables always add up to the net sales, and an invoice in EUR counts at its own exchange rate. The period is in the address. | **Receivables**: who has to pay and how late, starting with the largest overdue amount. |
