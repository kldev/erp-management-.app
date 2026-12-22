package erp.seed;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Invoices in every status. Three of the sample orders stay without one. */
class InvoicesSeed implements SeedStep {

    private static final int DAYS_TO_PAY = 14;

    /** In percent. A test compares them with the rates in the database. */
    static final Map<String, BigDecimal> VAT_RATES =
            Map.of(
                    "standard", new BigDecimal("23"),
                    "reduced", new BigDecimal("8"),
                    "super_reduced", new BigDecimal("5"),
                    "zero", new BigDecimal("0"));

    static final List<Invoice> INVOICES =
            List.of(
                    // The oldest goes first, so numbers grow together with dates. It is overdue.
                    service(
                                    1,
                                    "Hotel Pod Łabędziem",
                                    Status.SENT,
                                    line(
                                            "Montaż mebli",
                                            "standard",
                                            12,
                                            "85.00",
                                            "1020.00",
                                            "234.60"),
                                    line(
                                            "Dojazd ekipy",
                                            "standard",
                                            1,
                                            "150.00",
                                            "150.00",
                                            "34.50"))
                            .issuedDaysAgo(45),
                    ofOrder(2, 1, Status.PAID, "523.53", "227.60"),
                    ofOrder(3, 2, Status.SENT, "114.54", "23.81", "14.20"),
                    // A cancelled invoice keeps its number, and the order gets another one.
                    ofOrder(4, 4, Status.CANCELLED, "661.66"),
                    ofOrder(5, 4, Status.SENT, "661.66"),
                    ofOrder(6, 3, Status.DRAFT, "514.95", "30.24"),
                    service(
                            7,
                            "Biuro Plus",
                            Status.DRAFT,
                            line("Konserwacja krzeseł", "standard", 10, "25.00", "250.00", "57.50"),
                            line("Wniesienie mebli", "standard", 3, "40.00", "120.00", "27.60"),
                            line("Wywóz starych mebli", "reduced", 1, "180.00", "180.00", "14.40")),
                    // In EUR, as its order.
                    ofOrder(8, 9, Status.SENT, "206.77"),
                    // Still without evidence that the goods have left Poland.
                    ofOrder(9, 10, Status.SENT, "0.00").withoutVat(),
                    // The stand-in for VIES knows no such number, so it will be sent with Polish
                    // VAT.
                    ofOrder(10, 11, Status.DRAFT, "206.77"));

    enum Status {
        DRAFT,
        SENT,
        PAID,
        CANCELLED
    }

    /** Net and VAT are written down here, and a test counts them again. Only goods have a SKU. */
    record Line(
            String sku,
            String name,
            String vatCategory,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal discount,
            BigDecimal net,
            BigDecimal vat,
            boolean toEu) {

        /** Goods for a company in another EU country have 0%, whatever their category. */
        BigDecimal vatRate() {
            return toEu ? BigDecimal.ZERO : VAT_RATES.get(vatCategory);
        }

        private Line withoutVat() {
            return new Line(sku, name, vatCategory, quantity, unitPrice, discount, net, vat, true);
        }

        /** For a price and a net amount that come from the order, the VAT is counted again. */
        private Line with(BigDecimal price, BigDecimal amount) {
            var due = amount.multiply(vatRate()).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
            return new Line(sku, name, vatCategory, quantity, price, discount, amount, due, toEu);
        }

        /**
         * Under the names that the procedure reads. No sample text needs escaping. Only a sent
         * invoice in EUR has a rate, and then also the VAT in PLN.
         */
        private String toJson(ExchangeRate rate) {
            return """
            {"sku":%s,"name":"%s","vat_category":"%s","quantity":%d,"unit_price":%s,\
            "discount":%s,"net":%s,"vat_rate":%s,"vat_country":"PL","tax_basis":"%s",\
            "vat":%s,"gross":%s,"vat_pln":%s}\
            """
                    .formatted(
                            sku == null ? "null" : '"' + sku + '"',
                            name,
                            vatCategory,
                            quantity,
                            unitPrice,
                            discount,
                            net,
                            vatRate(),
                            toEu ? "intra_eu_supply" : "domestic",
                            vat,
                            net.add(vat),
                            rate == null ? "null" : rate.toPln(vat));
        }
    }

    /** Without an order it is for services. */
    record Invoice(
            UUID id,
            OrdersSeed.Order order,
            CustomersSeed.Customer customer,
            Status status,
            int daysAgo,
            List<Line> lines) {

        Invoice issuedDaysAgo(int days) {
            return new Invoice(id, order, customer, status, days, lines);
        }

        Invoice withoutVat() {
            var exempt = lines.stream().map(Line::withoutVat).toList();
            return new Invoice(id, order, customer, status, daysAgo, exempt);
        }

        /** It may be sent only with a valid VAT number of the buyer. */
        boolean isWithoutVat() {
            return lines.stream().allMatch(Line::toEu);
        }

        String deliveryCountry() {
            return order == null ? "PL" : order.address().country();
        }

        BigDecimal netTotal() {
            return lines.stream().map(Line::net).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal vatTotal() {
            return lines.stream().map(Line::vat).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal grossTotal() {
            return netTotal().add(vatTotal());
        }

        boolean inEuro() {
            return order != null && order.inEuro();
        }

        /** With the amounts of its order, which was saved at this rate. */
        Invoice at(ExchangeRate orderRate) {
            var sold = order.at(orderRate).lines();
            var converted =
                    IntStream.range(0, lines.size())
                            .mapToObj(i ->
                                    lines.get(i).with(sold.get(i).unitPrice(), sold.get(i).net()))
                            .toList();
            return new Invoice(id, order, customer, status, daysAgo, converted);
        }

        private String linesAsJson(ExchangeRate rate) {
            return lines.stream()
                    .map(line -> line.toJson(rate))
                    .collect(Collectors.joining(",", "[", "]"));
        }
    }

    @Override
    public String name() {
        return "Invoices";
    }

    @Override
    public Summary run(Database database) throws SQLException {
        var today = LocalDate.now(ExchangeRate.POLAND);
        var added = new ArrayList<String>();
        var existing = new ArrayList<String>();
        var skipped = new ArrayList<String>();
        var rate = ExchangeRate.today(database);
        for (var invoice : INVOICES) {
            var customer = invoice.customer().name();
            if (database.exists("select from app.invoice_list where id = ?", invoice.id())) {
                existing.add(customer);
                continue;
            }
            var obstacle = obstacle(database, invoice, today, rate.isPresent());
            if (obstacle.isPresent()) {
                skipped.add("Invoice for " + customer + ": " + obstacle.get());
                continue;
            }
            // Somebody may have changed the customer, and an invoice copies the current data.
            var buyer =
                    database.findRow(
                                    """
                                    select kind, name, tax_country, tax_number,
                                           street, postal_code, city, country
                                    from app.customer_list where id = ?
                                    """,
                                    invoice.customer().id())
                            .orElseThrow();
            var orderVersion =
                    invoice.order() == null
                            ? null
                            : database.findRow(
                                            "select version from app.order_list where id = ?",
                                            invoice.order().id())
                                    .orElseThrow()[0];
            var priced =
                    invoice.inEuro()
                            ? invoice.at(ExchangeRate.ofOrder(database, invoice.order().id()))
                            : invoice;
            var ownRate = invoice.inEuro() ? rate.orElseThrow() : null;
            database.write(procedures -> {
                procedures.actAs(Database.SYSTEM);
                create(procedures, priced, orderVersion, buyer, today, ownRate);
            });
            added.add(numberOf(database, invoice) + " " + customer);
        }
        return new Summary(added, existing, skipped);
    }

    /**
     * The API would refuse such an invoice too. An order may have a customer who is inactive now.
     */
    private static Optional<String> obstacle(
            Database database, Invoice invoice, LocalDate today, boolean hasRate)
            throws SQLException {
        if (invoice.order() == null) {
            return database.exists(
                            "select from app.customer_list where id = ? and active",
                            invoice.customer().id())
                    ? Optional.empty()
                    : Optional.of("no such active customer");
        }
        if (!database.exists(
                """
                select from app.order_list
                where id = ? and status <> 'cancelled' and invoice_id is null
                """,
                invoice.order().id())) {
            return Optional.of("no such order to invoice");
        }
        if (invoice.isWithoutVat()) {
            var obstacle = vatNumberObstacle(database, invoice.customer(), today);
            if (obstacle.isPresent()) {
                return obstacle;
            }
        }
        return invoice.inEuro() && !hasRate ? Optional.of(ExchangeRate.MISSING) : Optional.empty();
    }

    /** Somebody may have changed the number, or VIES may have refused it today. */
    private static Optional<String> vatNumberObstacle(
            Database database, CustomersSeed.Customer customer, LocalDate today)
            throws SQLException {
        if (!database.exists(
                """
                select from app.customer_list
                where id = ? and kind = 'company' and tax_country = ? and tax_number = ?
                """,
                customer.id(),
                customer.taxCountry(),
                customer.taxNumber())) {
            return Optional.of("the VAT number has changed");
        }
        return database.exists(
                        """
                        select from app.vat_number_check_list
                        where country = ? and number = ? and checked_on = ? and not valid
                        """,
                        customer.taxCountry(),
                        customer.taxNumber(),
                        today)
                ? Optional.of("the VAT number is not valid today")
                : Optional.empty();
    }

    private static void create(
            Procedures procedures,
            Invoice invoice,
            Object orderVersion,
            Object[] buyer,
            LocalDate today,
            ExchangeRate rate)
            throws SQLException {
        var issued = today.minusDays(invoice.daysAgo());
        procedures.call(
                "call app.invoice_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)",
                invoice.id(),
                invoice.order() == null ? null : invoice.order().id(),
                invoice.customer().id(),
                invoice.deliveryCountry(),
                issued.plusDays(DAYS_TO_PAY),
                rate == null ? "PLN" : "EUR",
                invoice.netTotal(),
                invoice.vatTotal(),
                invoice.grossTotal(),
                invoice.linesAsJson(null));
        if (invoice.order() != null) {
            procedures.call("call app.order_invoiced(?, ?)", invoice.order().id(), orderVersion);
        }
        switch (invoice.status()) {
            case DRAFT -> {}
            case SENT -> send(procedures, invoice, buyer, issued, rate);
            case PAID -> {
                send(procedures, invoice, buyer, issued, rate);
                procedures.call("call app.invoice_pay(?, ?)", invoice.id(), 2L);
            }
            case CANCELLED -> {
                send(procedures, invoice, buyer, issued, rate);
                procedures.call("call app.invoice_cancel(?, ?)", invoice.id(), 2L);
            }
        }
    }

    private static void send(
            Procedures procedures,
            Invoice invoice,
            Object[] buyer,
            LocalDate issued,
            ExchangeRate rate)
            throws SQLException {
        if (invoice.isWithoutVat()) {
            // The answer that the stand-in for VIES would give. A result from before stays.
            procedures.call(
                    "call app.vat_number_check_save(?, ?, ?, true)", buyer[2], buyer[3], issued);
        }
        var parameters = new ArrayList<>();
        parameters.add(invoice.id());
        parameters.add(issued);
        parameters.addAll(Arrays.asList(buyer));
        parameters.add(rate == null ? null : rate.rate());
        parameters.add(rate == null ? null : rate.table());
        parameters.add(rate == null ? null : rate.publishedOn());
        parameters.add(invoice.netTotal());
        parameters.add(invoice.vatTotal());
        parameters.add(invoice.grossTotal());
        parameters.add(invoice.linesAsJson(rate));
        procedures.call(
                "call app.invoice_send(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, 1, null)",
                parameters.toArray());
    }

    private static Object numberOf(Database database, Invoice invoice) throws SQLException {
        return database.findRow(
                        "select coalesce(number, 'Draft') from app.invoice_list where id = ?",
                        invoice.id())
                .orElseThrow()[0];
    }

    /** Takes the lines of the order as they are and adds only the VAT of each. */
    private static Invoice ofOrder(int number, int orderNumber, Status status, String... vat) {
        var order =
                OrdersSeed.ORDERS.stream()
                        .filter(other -> other.id().equals(CatalogSeed.id(600 + orderNumber)))
                        .findFirst()
                        .orElseThrow();
        if (order.lines().size() != vat.length) {
            throw new IllegalArgumentException("One VAT amount for each line of the order");
        }
        var lines = new ArrayList<Line>();
        for (var line : order.lines()) {
            var product = line.product();
            lines.add(
                    new Line(
                            product.sku(),
                            product.name(),
                            product.vatCategory(),
                            line.quantity(),
                            product.price(),
                            line.discount(),
                            line.net(),
                            new BigDecimal(vat[lines.size()]),
                            false));
        }
        return new Invoice(
                CatalogSeed.id(700 + number),
                order,
                order.customer(),
                status,
                0,
                List.copyOf(lines));
    }

    private static Invoice service(int number, String customerName, Status status, Line... lines) {
        var customer =
                CustomersSeed.CUSTOMERS.stream()
                        .filter(other -> other.name().equals(customerName))
                        .findFirst()
                        .orElseThrow();
        return new Invoice(CatalogSeed.id(700 + number), null, customer, status, 0, List.of(lines));
    }

    private static Line line(
            String name, String vatCategory, int quantity, String price, String net, String vat) {
        return new Line(
                null,
                name,
                vatCategory,
                quantity,
                new BigDecimal(price),
                BigDecimal.ZERO,
                new BigDecimal(net),
                new BigDecimal(vat),
                false);
    }
}
