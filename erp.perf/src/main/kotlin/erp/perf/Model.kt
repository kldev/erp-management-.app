package erp.perf

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class User(
    val id: UUID,
    val email: String,
    val name: String,
    val roles: List<String>,
    val createdAt: Instant,
)

class Category(val id: UUID, val name: String, val createdAt: Instant, val author: User)

enum class Vat(val code: String, val rate: Int) {
    STANDARD("standard", 23),
    REDUCED("reduced", 8),
    SUPER_REDUCED("super_reduced", 5),
}

class Product(
    val id: UUID,
    val sku: String,
    val name: String,
    val category: Category,
    val price: Money,
    val cost: Money,
    val vat: Vat,
    val lowStockThreshold: Int,
    val active: Boolean,
    val createdAt: Instant,
    val author: User,
) {
    var stock = 0
    /** A product that has never come has no row in the stock at all. */
    var everInStock = false
}

class Address(val street: String, val postalCode: String, val city: String, val country: String)

/** A customer or a supplier. Only a person has no tax number. */
class Partner(
    val id: UUID,
    val name: String,
    val taxNumber: String?,
    val email: String,
    val phone: String,
    val address: Address,
    val active: Boolean,
    val createdAt: Instant,
    val author: User,
) {
    val kind = if (taxNumber == null) "person" else "company"
    val taxCountry = taxNumber?.let { address.country }
    val abroad = address.country != POLAND

    companion object {
        const val POLAND = "PL"
    }
}

/** A change of a status, made by somebody. */
class Move(val at: Instant, val by: User)

class Order(
    val id: UUID,
    val number: String,
    val requestKey: UUID,
    val customer: Partner,
    val pickup: Boolean,
    val address: Address,
    val rate: Rate?,
    val lines: List<OrderLine>,
    val created: Move,
    val shipped: Move?,
    val delivered: Move?,
    val cancelled: Move?,
) {
    val net = lines.map(OrderLine::net).sum()
    val status =
        when {
            cancelled != null -> "cancelled"
            delivered != null -> "delivered"
            shipped != null -> "shipped"
            else -> "pending"
        }
    val moves = listOfNotNull(shipped, delivered, cancelled)
}

class OrderLine(
    val product: Product,
    val quantity: Int,
    val unitPrice: Money,
    val discount: Int,
) {
    val net = unitPrice.times(quantity, discount)
}

class Purchase(
    val id: UUID,
    val number: String,
    val requestKey: UUID,
    val digest: String,
    val supplier: Partner,
    val inEuro: Boolean,
    /** From the day of the submission. */
    val rate: Rate?,
    val lines: List<PurchaseLine>,
    val created: Move,
    val submitted: Move?,
    val approved: Move?,
    val received: Move?,
    val cancelled: Move?,
) {
    val net = lines.map(PurchaseLine::net).sum()
    val status =
        when {
            cancelled != null -> "cancelled"
            received != null -> "received"
            approved != null -> "approved"
            submitted != null -> "submitted"
            else -> "draft"
        }
    val moves = listOfNotNull(submitted, approved, received, cancelled)
}

class PurchaseLine(val product: Product, val quantity: Int, val unitCost: Money) {
    val net = unitCost.times(quantity)
}

class InvoiceItem(
    val sku: String?,
    val name: String,
    val vat: Vat,
    val quantity: Int,
    val unitPrice: Money,
    val discount: Int,
    val net: Money,
)

class Invoice(
    val id: UUID,
    val order: Order?,
    val customer: Partner,
    val deliveryCountry: String,
    val inEuro: Boolean,
    /** From the issue date, so a draft has none. */
    val rate: Rate?,
    val dueDate: LocalDate,
    val items: List<InvoiceItem>,
    /** Sent to a company in another country of the EU, whose number was valid on that day. */
    val withoutVat: Boolean,
    val created: Move,
    val sent: Move?,
    val paid: Move?,
    val cancelled: Move?,
) {
    /** Given in the order of sending. */
    var number: String? = null
    val net = items.map(InvoiceItem::net).sum()
    /** A draft counts the Polish VAT, because the number is checked only before sending. */
    val draftVat = items.map { it.net.percent(it.vat.rate) }.sum()
    val vat = if (withoutVat) Money(0) else draftVat
    val status =
        when {
            cancelled != null -> "cancelled"
            paid != null -> "paid"
            sent != null -> "sent"
            else -> "draft"
        }
    val moves = listOfNotNull(sent, paid, cancelled)
}

class Evidence(
    val id: UUID,
    val invoice: Invoice,
    val kind: String,
    val number: String,
    val date: LocalDate,
    val added: Move,
)

class NumberCheck(
    val country: String,
    val number: String,
    val day: LocalDate,
    val valid: Boolean,
    val at: Instant,
    /** Without VIES. */
    val confirmedBy: User?,
)

class Movement(
    val id: UUID,
    val product: Product,
    val type: String,
    val change: Int,
    val after: Int,
    val reason: String?,
    val documentType: String?,
    val documentId: UUID?,
    val documentNumber: String?,
    val move: Move,
)
