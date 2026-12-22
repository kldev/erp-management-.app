package erp.perf

import java.util.UUID

/** One row of the change log, as the triggers would write it: only the columns that changed. */
class Change(
    val table: String,
    val row: UUID,
    val operation: String,
    val move: Move,
    val json: String,
)

/** What the triggers skipped during the load would have recorded. */
class History(private val basics: Basics, private val documents: Documents) {

    fun changes(): Sequence<Change> = sequence {
        // Nobody signed in made the accounts, so each person is the author of the own one.
        for (user in basics.users) {
            val move = Move(user.createdAt, user)
            yield(
                insert(
                    "accounts",
                    user.id,
                    move,
                    "email" to user.email,
                    "name" to user.name,
                    "status" to "active",
                    "password_changed_at" to user.createdAt,
                ),
            )
            for (role in user.roles) {
                yield(insert("account_roles", user.id, move, "role" to role))
            }
        }
        for (category in basics.categories) {
            val move = Move(category.createdAt, category.author)
            yield(
                insert("categories", category.id, move, "name" to category.name, "active" to true),
            )
        }
        basics.products.forEach { yield(product(it)) }
        basics.customers.forEach { yield(partner("customers", it, "kind" to it.kind)) }
        basics.suppliers.forEach { yield(partner("suppliers", it)) }
        documents.orders.forEach { yieldAll(order(it)) }
        documents.purchases.forEach { yieldAll(purchase(it)) }
        documents.invoices.forEach { yieldAll(invoice(it)) }
        documents.evidence.forEach { yield(evidence(it)) }
    }

    private fun product(product: Product) =
        insert(
            "products",
            product.id,
            Move(product.createdAt, product.author),
            "sku" to product.sku,
            "name" to product.name,
            "description" to "",
            "category_id" to product.category.id,
            "price" to product.price,
            "price_currency" to "PLN",
            "cost" to product.cost,
            "cost_currency" to "PLN",
            "vat_category" to product.vat.code,
            "low_stock_threshold" to product.lowStockThreshold,
            "active" to product.active,
        )

    private fun partner(table: String, partner: Partner, vararg more: Pair<String, Any?>) =
        insert(
            table,
            partner.id,
            Move(partner.createdAt, partner.author),
            *more,
            "name" to partner.name,
            "tax_country" to partner.taxCountry,
            "tax_number" to partner.taxNumber,
            "email" to partner.email,
            "phone" to partner.phone,
            "street" to partner.address.street,
            "postal_code" to partner.address.postalCode,
            "city" to partner.address.city,
            "country" to partner.address.country,
            "active" to partner.active,
        )

    private fun order(order: Order) = sequence {
        yield(
            insert(
                "orders",
                order.id,
                order.created,
                "number" to order.number,
                "customer_id" to order.customer.id,
                "status" to "pending",
                "pickup" to order.pickup,
                "street" to order.address.street,
                "postal_code" to order.address.postalCode,
                "city" to order.address.city,
                "country" to order.address.country,
                "currency" to currency(order.rate != null),
                *rate(order.rate),
                "net_total" to order.net,
            ),
        )
        yieldAll(
            moves(
                "orders",
                order.id,
                "pending",
                Step("shipped", "shipped_at", order.shipped),
                Step("delivered", "delivered_at", order.delivered),
                Step("cancelled", "cancelled_at", order.cancelled),
            ),
        )
    }

    private fun purchase(purchase: Purchase) = sequence {
        yield(
            insert(
                "purchase_orders",
                purchase.id,
                purchase.created,
                "number" to purchase.number,
                "supplier_id" to purchase.supplier.id,
                "status" to "draft",
                "author_id" to purchase.created.by.id,
                "currency" to currency(purchase.inEuro),
                "net_total" to purchase.net,
            ),
        )
        yieldAll(
            moves(
                "purchase_orders",
                purchase.id,
                "draft",
                Step("submitted", "submitted_at", purchase.submitted, *rate(purchase.rate)),
                Step(
                    "approved",
                    "approved_at",
                    purchase.approved,
                    "approved_by" to purchase.approved?.by?.id,
                ),
                Step(
                    "received",
                    "received_at",
                    purchase.received,
                    "received_by" to purchase.received?.by?.id,
                ),
                Step("cancelled", "cancelled_at", purchase.cancelled),
            ),
        )
    }

    private fun invoice(invoice: Invoice) = sequence {
        val draftGross = invoice.net + invoice.draftVat
        yield(
            insert(
                "invoices",
                invoice.id,
                invoice.created,
                "order_id" to invoice.order?.id,
                "customer_id" to invoice.customer.id,
                "status" to "draft",
                "delivery_country" to invoice.deliveryCountry,
                "currency" to currency(invoice.inEuro),
                "due_date" to invoice.dueDate,
                "net_total" to invoice.net,
                "vat_total" to invoice.draftVat,
                "gross_total" to draftGross,
            ),
        )
        val sent = invoice.sent ?: return@sequence
        val buyer = invoice.customer
        val filled =
            arrayOf(
                "number" to invoice.number,
                "issue_date" to sent.at.day,
                "buyer_kind" to buyer.kind,
                "buyer_name" to buyer.name,
                "buyer_tax_country" to buyer.taxCountry,
                "buyer_tax_number" to buyer.taxNumber,
                "buyer_street" to buyer.address.street,
                "buyer_postal_code" to buyer.address.postalCode,
                "buyer_city" to buyer.address.city,
                "buyer_country" to buyer.address.country,
                *rate(invoice.rate),
            )
        val changes =
            filled.map { (name, new) -> Triple(name, null, new) } +
                Triple("status", "draft", "sent") +
                Triple("vat_total", invoice.draftVat, invoice.vat) +
                Triple("gross_total", draftGross, invoice.net + invoice.vat)
        yield(Change("invoices", invoice.id, "update", sent, json(changes)))
        yieldAll(
            moves(
                "invoices",
                invoice.id,
                "sent",
                Step("paid", "paid_at", invoice.paid),
                Step("cancelled", "cancelled_at", invoice.cancelled),
            ),
        )
    }

    private fun evidence(evidence: Evidence) =
        insert(
            "export_evidence",
            evidence.id,
            evidence.added,
            "invoice_id" to evidence.invoice.id,
            "kind" to evidence.kind,
            "document_number" to evidence.number,
            "document_date" to evidence.date,
        )

    private class Step(
        val status: String,
        val column: String,
        val move: Move?,
        vararg val more: Pair<String, Any?>,
    )

    /** One update for each step that has happened, each from the status before it. */
    private fun moves(table: String, id: UUID, start: String, vararg steps: Step) = sequence {
        var before = start
        for (step in steps) {
            val move = step.move ?: continue
            val changes =
                step.more.map { (name, new) -> Triple(name, null, new) } +
                    Triple("status", before, step.status) +
                    Triple(step.column, null, move.at)
            yield(Change(table, id, "update", move, json(changes)))
            before = step.status
        }
    }

    private fun insert(table: String, id: UUID, move: Move, vararg values: Pair<String, Any?>) =
        Change(
            table,
            id,
            "insert",
            move,
            json(values.map { (name, new) -> Triple(name, null, new) }),
        )

    private fun currency(inEuro: Boolean) = if (inEuro) "EUR" else "PLN"

    private fun rate(rate: Rate?): Array<Pair<String, Any?>> =
        arrayOf(
            "exchange_rate" to rate?.text,
            "exchange_rate_table" to rate?.table,
            "exchange_rate_date" to rate?.publishedOn,
        )
}

/** Each column with its old and new value, without those that stayed the same. */
internal fun json(changes: List<Triple<String, Any?, Any?>>) =
    changes
        .filter { (_, old, new) -> old != new }
        .joinToString(",", "{", "}") { (name, old, new) ->
            "\"$name\":{\"old\":${jsonValue(old)},\"new\":${jsonValue(new)}}"
        }

private fun jsonValue(value: Any?): String =
    when (value) {
        null,
        is Boolean,
        is Int,
        is Money,
        is Decimal -> value.toString()
        else -> "\"${value.toString().replace("\\", "\\\\").replace("\"", "\\\"")}\""
    }
