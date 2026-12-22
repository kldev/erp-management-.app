package erp.perf

import java.sql.Connection

/**
 * Writes everything, parents before children. The VAT rates are already there: they are the law.
 */
class Load(
    private val basics: Basics,
    private val documents: Documents,
    private val dice: Dice,
    private val passwordHashOf: (User) -> String,
    private val report: (String) -> Unit,
) {
    fun run(connection: Connection): Long {
        val copy = Copy(connection, report)
        people(copy)
        catalog(copy)
        partners(copy)
        tax(copy)
        orders(copy)
        purchases(copy)
        invoices(copy)
        stock(copy)
        copy.rows(
            "app.document_numbers",
            "kind, year, last_number",
            documents.lastNumbers.entries,
        ) { (key, last) ->
            add(key.first, key.second, last)
        }
        copy.rows(
            "audit.change_log",
            "table_name, row_id, operation, changes, actor_id, changed_at",
            History(basics, documents).changes(),
        ) { change ->
            add(change.table, change.row, change.operation, change.json)
            add(change.move.by.id, change.move.at)
        }
        return copy.total
    }

    private fun people(copy: Copy) {
        copy.rows(
            "app.accounts",
            "id, email, name, password_hash, must_change_password, password_changed_at",
            basics.users,
        ) {
            add(it.id, it.email, it.name, passwordHashOf(it), false, it.createdAt)
        }
        copy.rows(
            "app.account_roles",
            "account_id, role",
            basics.users.flatMap { user -> user.roles.map { user to it } },
        ) { (user, role) ->
            add(user.id, role)
        }
        // Ended ones, so nobody can use them.
        copy.rows(
            "app.sessions",
            "key_hash, account_id, created_at, last_used_at, ended_at",
            basics.users.flatMap { user -> List(20) { user } },
        ) { user ->
            val start = dice.moment(basics.first, 30)
            add(dice.bytes(32), user.id, start, start.plusSeconds(3_000), start.plusSeconds(3_600))
        }
    }

    private fun catalog(copy: Copy) {
        copy.rows("app.categories", "id, name, created_at, created_by", basics.categories) {
            add(it.id, it.name, it.createdAt, it.author.id)
        }
        copy.rows(
            "app.products",
            "id, sku, name, description, category_id, price, price_currency, cost, cost_currency, " +
                "vat_category, low_stock_threshold, active, created_at, created_by",
            basics.products,
        ) {
            add(it.id, it.sku, it.name, "", it.category.id, it.price, "PLN", it.cost, "PLN")
            add(it.vat.code, it.lowStockThreshold, it.active, it.createdAt, it.author.id)
        }
    }

    private fun partners(copy: Copy) {
        val columns =
            "id, name, tax_country, tax_number, email, phone, street, postal_code, city, country, " +
                "active, created_at, created_by"
        fun Row.partner(partner: Partner) {
            add(partner.id, partner.name, partner.taxCountry, partner.taxNumber)
            add(partner.email, partner.phone)
            address(partner.address)
            add(partner.active, partner.createdAt, partner.author.id)
        }
        copy.rows("app.customers", "$columns, kind", basics.customers) {
            partner(it)
            add(it.kind)
        }
        copy.rows("app.suppliers", columns, basics.suppliers) { partner(it) }
    }

    private fun tax(copy: Copy) {
        copy.rows(
            "app.exchange_rates",
            "currency, document_day, rate, table_number, published_on, saved_at",
            basics.rates.entries,
        ) { (day, rate) ->
            add("EUR", day, rate.text, rate.table, rate.publishedOn)
            add(day.atStartOfDay(WARSAW).toInstant())
        }
        copy.rows(
            "app.vat_number_checks",
            "country, number, checked_on, valid, checked_at, source, confirmed_by, note",
            documents.numberChecks,
        ) {
            add(it.country, it.number, it.day, it.valid, it.at)
            add(if (it.confirmedBy == null) "vies" else "manual", it.confirmedBy?.id)
            add(it.confirmedBy?.let { "Letter from the tax office" })
        }
    }

    private fun orders(copy: Copy) {
        copy.rows(
            "app.orders",
            "id, number, request_key, customer_id, status, pickup, street, postal_code, city, " +
                "country, currency, exchange_rate, exchange_rate_table, exchange_rate_date, " +
                "net_total, shipped_at, delivered_at, cancelled_at, version, created_at, created_by",
            documents.orders,
        ) {
            add(it.id, it.number, it.requestKey, it.customer.id, it.status, it.pickup)
            address(it.address)
            money(it.rate != null, it.rate)
            add(it.net, it.shipped?.at, it.delivered?.at, it.cancelled?.at)
            add(1 + it.moves.size, it.created.at, it.created.by.id)
        }
        copy.rows(
            "app.order_lines",
            "order_id, position, product_id, sku, product_name, vat_category, quantity, " +
                "unit_price, discount, net",
            lines(documents.orders, Order::lines),
        ) { (order, position, line) ->
            val product = line.product
            add(order.id, position, product.id, product.sku, product.name, product.vat.code)
            add(line.quantity, line.unitPrice, line.discount, line.net)
        }
    }

    private fun purchases(copy: Copy) {
        copy.rows(
            "app.purchase_orders",
            "id, number, request_key, request_digest, supplier_id, status, author_id, currency, " +
                "exchange_rate, exchange_rate_table, exchange_rate_date, net_total, submitted_at, " +
                "approved_by, approved_at, received_by, received_at, cancelled_at, version, " +
                "created_at, created_by",
            documents.purchases,
        ) {
            add(it.id, it.number, it.requestKey, it.digest, it.supplier.id, it.status)
            add(it.created.by.id)
            money(it.inEuro, it.rate)
            add(it.net, it.submitted?.at, it.approved?.by?.id, it.approved?.at)
            add(it.received?.by?.id, it.received?.at, it.cancelled?.at)
            add(1 + it.moves.size, it.created.at, it.created.by.id)
        }
        copy.rows(
            "app.purchase_order_lines",
            "purchase_order_id, position, product_id, sku, product_name, vat_category, quantity, " +
                "unit_cost, net",
            lines(documents.purchases, Purchase::lines),
        ) { (purchase, position, line) ->
            val product = line.product
            add(purchase.id, position, product.id, product.sku, product.name, product.vat.code)
            add(line.quantity, line.unitCost, line.net)
        }
    }

    private fun invoices(copy: Copy) {
        copy.rows(
            "app.invoices",
            "id, number, order_id, customer_id, status, buyer_kind, buyer_name, buyer_tax_country, " +
                "buyer_tax_number, buyer_street, buyer_postal_code, buyer_city, buyer_country, " +
                "delivery_country, currency, exchange_rate, exchange_rate_table, " +
                "exchange_rate_date, issue_date, due_date, net_total, vat_total, gross_total, " +
                "paid_at, cancelled_at, version, created_at, created_by",
            documents.invoices,
        ) {
            add(it.id, it.number, it.order?.id, it.customer.id, it.status)
            // A draft shows the current customer instead of a copy.
            val buyer = it.customer.takeIf { _ -> it.sent != null }
            add(buyer?.kind, buyer?.name, buyer?.taxCountry, buyer?.taxNumber)
            address(buyer?.address)
            add(it.deliveryCountry)
            money(it.inEuro, it.rate)
            add(it.sent?.at?.day, it.dueDate, it.net, it.vat, it.net + it.vat)
            add(it.paid?.at, it.cancelled?.at)
            add(1 + it.moves.size, it.created.at, it.created.by.id)
        }
        copy.rows(
            "app.invoice_lines",
            "invoice_id, position, sku, name, vat_category, quantity, unit_price, discount, net, " +
                "vat_rate, vat_country, tax_basis, vat, gross, vat_pln",
            lines(documents.invoices, Invoice::items),
        ) { (invoice, position, item) ->
            val rate = if (invoice.withoutVat) 0 else item.vat.rate
            val vat = item.net.percent(rate)
            add(invoice.id, position, item.sku, item.name, item.vat.code, item.quantity)
            add(item.unitPrice, item.discount, item.net, rate, Partner.POLAND)
            add(if (invoice.withoutVat) "intra_eu_supply" else "domestic", vat, item.net + vat)
            add(invoice.rate?.toPln(vat))
        }
        copy.rows(
            "app.export_evidence",
            "id, invoice_id, kind, document_number, document_date, added_at, added_by",
            documents.evidence,
        ) {
            add(it.id, it.invoice.id, it.kind, it.number, it.date, it.added.at, it.added.by.id)
        }
    }

    private fun stock(copy: Copy) {
        copy.rows(
            "app.stock_items",
            "product_id, quantity",
            basics.products.filter(Product::everInStock),
        ) {
            add(it.id, it.stock)
        }
        // Normally kept by a trigger, and those do not run here.
        copy.rows(
            "app.low_stock_products",
            "product_id",
            basics.products.filter { it.lowStockThreshold > 0 && it.stock <= it.lowStockThreshold },
        ) {
            add(it.id)
        }
        // Their position is given by the database, so they must come in the order of time.
        copy.rows(
            "app.stock_movements",
            "id, product_id, type, change, quantity_after, reason, document_type, document_id, " +
                "document_number, created_at, created_by",
            documents.movements,
        ) {
            add(it.id, it.product.id, it.type, it.change, it.after, it.reason)
            add(it.documentType, it.documentId, it.documentNumber, it.move.at, it.move.by.id)
        }
    }

    private fun Row.address(address: Address?) =
        add(address?.street, address?.postalCode, address?.city, address?.country)

    private fun Row.money(inEuro: Boolean, rate: Rate?) =
        add(if (inEuro) "EUR" else "PLN", rate?.text, rate?.table, rate?.publishedOn)

    private fun <D, L> lines(documents: List<D>, linesOf: (D) -> List<L>) =
        documents.asSequence().flatMap { document ->
            linesOf(document).asSequence().mapIndexed { index, line ->
                Triple(document, index + 1, line)
            }
        }
}
