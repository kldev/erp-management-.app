package erp.perf

import java.time.Instant
import java.time.LocalDate
import java.util.PriorityQueue
import java.util.UUID

/**
 * Orders, purchases, invoices and the stock they change. Everything happens in the order of time,
 * so the stock never drops below zero and every number of a document comes after the earlier ones.
 */
class Documents(
    private val sizes: Sizes,
    private val dice: Dice,
    private val basics: Basics,
) {
    val orders = ArrayList<Order>(sizes.invoices)
    val purchases = ArrayList<Purchase>(sizes.purchases)
    val movements = ArrayList<Movement>()
    val invoices: List<Invoice>
    val evidence: List<Evidence>
    val numberChecks: Collection<NumberCheck>
        get() = checks.values

    /** The last number of each kind in each year. */
    val lastNumbers = sortedMapOf<Pair<String, Int>, Int>(compareBy({ it.first }, { it.second }))

    private val sales = basics.with("sales")
    private val warehouse = basics.with("warehouse")
    private val buyers = basics.with("purchasing")
    private val finance = basics.with("finance")
    private val checks = HashMap<Triple<String, String, LocalDate>, NumberCheck>()

    init {
        openStock()
        trade()
        invoices = invoices()
        evidence = invoices.mapNotNull(::evidence)
    }

    private fun openStock() {
        val at = basics.first.atTime(Dice.OPENING).atZone(WARSAW).toInstant()
        for (product in basics.products) {
            // Some products have not come yet.
            if (dice.chance(97.0)) {
                adjust(product, dice.number(20..400), "Opening stock", at)
            }
        }
    }

    private class Event(val at: Instant, val run: () -> Unit)

    private fun trade() {
        val events = PriorityQueue<Event>(compareBy(Event::at))
        fun plan(count: Int, run: (Instant) -> Unit) =
            repeat(count) {
                val at = dice.moment(basics.first, sizes.days)
                events += Event(at) { run(at) }
            }
        plan(sizes.invoices) { at ->
            val order = order(at)
            orders += order
            order.lines.forEach { move(it.product, "issue", -it.quantity, order.created, order) }
            order.cancelled?.let { back ->
                events +=
                    Event(back.at) {
                        order.lines.forEach { move(it.product, "return", it.quantity, back, order) }
                    }
            }
        }
        plan(sizes.purchases) { at ->
            val purchase = purchase(at)
            purchases += purchase
            purchase.received?.let { came ->
                events +=
                    Event(came.at) {
                        purchase.lines.forEach { line ->
                            move(line.product, "receipt", line.quantity, came, purchase)
                        }
                    }
            }
        }
        // Damaged goods, and what somebody found while counting.
        plan(sizes.invoices / 5) { at ->
            val product = dice.of(basics.products)
            if (product.stock > 5 && dice.chance(70.0)) {
                adjust(product, -dice.number(1..5), "Damaged", at)
            } else {
                adjust(product, dice.number(1..5), "Stocktaking", at)
            }
        }
        while (true) {
            (events.poll() ?: break).run()
        }
    }

    private fun order(at: Instant): Order {
        val customer = basics.customers[dice.popular(basics.customers.size)]
        val pickup = dice.chance(15.0)
        val rate = if (customer.abroad && dice.chance(70.0)) rateOf(at) else null
        val lines = LinkedHashMap<Product, OrderLine>()
        val wanted = dice.number(1..5)
        while (lines.size < wanted) {
            val product = basics.products[dice.popular(basics.products.size)]
            if (product.stock == 0) {
                continue
            }
            val quantity = dice.number(1..minOf(product.stock, 10))
            val price = rate?.fromPln(product.price) ?: product.price
            val discount = if (dice.chance(20.0)) dice.number(1..4) * 5 else 0
            lines[product] = OrderLine(product, quantity, price, discount)
        }
        val by = dice.of(sales)
        val cancelled = if (dice.chance(4.0)) dice.later(at, 1..48) else null
        val shipped = if (cancelled == null) dice.later(at, 3..72) else null
        val delivered = shipped?.let { dice.later(it, 12..96) }
        return Order(
            dice.id(at),
            number("SO", at.day.year),
            dice.id(at),
            customer,
            pickup,
            if (pickup) WAREHOUSE else customer.address,
            rate,
            lines.values.toList(),
            Move(at, by),
            shipped?.let { Move(it, by) },
            delivered?.let { Move(it, by) },
            cancelled?.let { Move(it, by) },
        )
    }

    private fun purchase(at: Instant): Purchase {
        val supplier = dice.of(basics.suppliers)
        val inEuro = supplier.abroad && dice.chance(70.0)
        val author = dice.of(buyers)
        val approver = dice.of(buyers.filter { it != author })
        val never = dice.chance(3.0)
        val submitted = dice.later(at, 1..24)
        val approved = if (never) null else submitted?.let { dice.later(it, 1..48) }
        val received = approved?.let { dice.later(it, 72..360) }
        val cancelled = if (never) submitted?.let { dice.later(it, 1..48) } else null
        // The costs are in PLN in the catalog, and the supplier has a price of his own.
        val today = rateOf(at)
        val lines = LinkedHashMap<Product, PurchaseLine>()
        val wanted = dice.number(1..12)
        while (lines.size < wanted) {
            val product = dice.of(basics.products)
            val cost = if (inEuro) today.fromPln(product.cost) else product.cost
            lines[product] = PurchaseLine(product, dice.number(5..100), cost)
        }
        return Purchase(
            dice.id(at),
            number("PO", at.day.year),
            dice.id(at),
            dice.bytes(32).toHexString(),
            supplier,
            inEuro,
            if (inEuro) submitted?.let(::rateOf) else null,
            lines.values.toList(),
            Move(at, author),
            submitted?.let { Move(it, author) },
            approved?.let { Move(it, approver) },
            received?.let { Move(it, dice.of(warehouse)) },
            cancelled?.let { Move(it, author) },
        )
    }

    /** Nine of ten are for an order, the others for services. */
    private fun invoices(): List<Invoice> {
        val ready =
            orders
                .filter { it.cancelled == null }
                .mapNotNull { order -> dice.later(order.created.at, 1..48)?.let { order to it } }
        val forOrders =
            dice.shuffled(ready).take(sizes.invoices * 9 / 10).map { (order, at) ->
                invoice(at, order, order.customer, itemsOf(order))
            }
        // Abroad a service has rules of its own, which this program does not know.
        val atHome = basics.customers.filter { !it.abroad }
        val forServices =
            List(sizes.invoices - forOrders.size) {
                val at = dice.moment(basics.first, sizes.days)
                invoice(at, null, dice.of(atHome), List(dice.number(1..3)) { service() })
            }
        return (forOrders + forServices)
            .sortedBy { (it.sent ?: it.created).at }
            .onEach { invoice ->
                invoice.number = invoice.sent?.let { number("INV", it.at.day.year) }
            }
    }

    private fun invoice(
        at: Instant,
        order: Order?,
        customer: Partner,
        items: List<InvoiceItem>,
    ): Invoice {
        val by = dice.of(finance)
        // Only fresh drafts wait, the older ones were sent long ago.
        val fresh = dice.later(at, 240..241) == null
        val sent = if (fresh && dice.chance(25.0)) null else dice.later(at, 0..1)
        val cancelled = if (dice.chance(2.0)) sent?.let { dice.later(it, 2..96) } else null
        val old = dice.later(at, 2880..2881) != null
        val pays = cancelled == null && dice.chance(if (old) 99.5 else 90.0)
        val paid = if (pays) sent?.let { dice.later(it, 12..900) } else null
        val country = order?.address?.country ?: Partner.POLAND
        val valid = sent != null && country != Partner.POLAND && isValid(customer, sent, by)
        val inEuro = order?.rate != null
        return Invoice(
            dice.id(at),
            order,
            customer,
            country,
            inEuro,
            if (inEuro) sent?.let(::rateOf) else null,
            (sent ?: at).day.plusDays(dice.of(listOf(7L, 14L, 14L, 30L))),
            items,
            valid,
            Move(at, by),
            sent?.let { Move(it, by) },
            paid?.let { Move(it, by) },
            cancelled?.let { Move(it, by) },
        )
    }

    /** One check a day, shared by all invoices of the customer. */
    private fun isValid(customer: Partner, sent: Instant, by: User): Boolean {
        val number = customer.taxNumber ?: return false
        val country = customer.address.country
        return checks
            .getOrPut(Triple(country, number, sent.day)) {
                // The same rule as in the stand-in for VIES.
                val valid = !number.endsWith("6")
                val at = sent.day.atStartOfDay(WARSAW).toInstant()
                val manual = by.takeIf { valid && dice.chance(3.0) }
                NumberCheck(country, number, sent.day, valid, at, manual)
            }
            .valid
    }

    private fun evidence(invoice: Invoice): Evidence? {
        val sent = invoice.sent
        if (
            !invoice.withoutVat || sent == null || invoice.cancelled != null || !dice.chance(92.0)
        ) {
            return null
        }
        val at = dice.later(sent.at, 48..240) ?: return null
        val kind = dice.of(listOf("cmr", "cmr", "carrier_confirmation", "buyer_confirmation"))
        val number = "${kind.take(3).uppercase()}/${invoice.number}"
        return Evidence(dice.id(at), invoice, kind, number, at.day, Move(at, dice.of(finance)))
    }

    private fun itemsOf(order: Order) =
        order.lines.map { line ->
            val (sku, name, vat) = line.product.run { Triple(sku, name, vat) }
            InvoiceItem(sku, name, vat, line.quantity, line.unitPrice, line.discount, line.net)
        }

    private fun service(): InvoiceItem {
        val price = Money(dice.number(50..2_000) * 100L)
        val quantity = dice.number(1..8)
        val name = dice.of(SERVICES)
        return InvoiceItem(null, name, Vat.STANDARD, quantity, price, 0, price.times(quantity))
    }

    private fun rateOf(at: Instant) = basics.rates.getValue(at.day)

    private fun number(kind: String, year: Int): String {
        val next = lastNumbers.merge(kind to year, 1, Int::plus)!!
        return "$kind-$year-%05d".format(next)
    }

    private fun adjust(product: Product, change: Int, reason: String, at: Instant) {
        val by = Move(at, dice.of(warehouse))
        add(product, "adjustment", change, by, reason, null, null, null)
    }

    private fun move(product: Product, type: String, change: Int, move: Move, order: Order) =
        add(product, type, change, move, null, "order", order.id, order.number)

    private fun move(product: Product, type: String, change: Int, move: Move, purchase: Purchase) =
        add(product, type, change, move, null, "purchase_order", purchase.id, purchase.number)

    private fun add(
        product: Product,
        type: String,
        change: Int,
        move: Move,
        reason: String?,
        documentType: String?,
        documentId: UUID?,
        documentNumber: String?,
    ) {
        product.stock += change
        product.everInStock = true
        check(product.stock >= 0) { "The stock of ${product.sku} is below zero" }
        movements +=
            Movement(
                dice.id(move.at),
                product,
                type,
                change,
                product.stock,
                reason,
                documentType,
                documentId,
                documentNumber,
                move,
            )
    }

    private companion object {
        val WAREHOUSE = Address("Składowa 1", "30-002", "Kraków", "PL")
        val SERVICES = listOf("Montaż mebli", "Transport", "Wniesienie", "Projekt biura")
    }
}
