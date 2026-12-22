package erp.seed;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Invoices in every status. Three of the sample orders stay without one. */
class InvoicesSeed implements SeedStep {

    private static final ZoneId POLAND = ZoneId.of("Europe/Warsaw");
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
                            line(
                                    "Wywóz starych mebli",
                                    "reduced",
                                    1,
                                    "180.00",
                                    "180.00",
                                    "14.40")));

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
            BigDecimal vat) {

        BigDecimal vatRate() {
            return VAT_RATES.get(vatCategory);
        }

        /** Under the names that the procedure reads. No sample text needs escaping. */
        private String toJson() {
            return """
            {"sku":%s,"name":"%s","vat_category":"%s","quantity":%d,"unit_price":%s,\
            "discount":%s,"net":%s,"vat_rate":%s,"vat_country":"PL","tax_basis":"domestic",\
            "vat":%s,"gross":%s}\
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
                            vat,
                            net.add(vat));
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

        BigDecimal netTotal() {
            return lines.stream().map(Line::net).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal vatTotal() {
            return lines.stream().map(Line::vat).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal grossTotal() {
            return netTotal().add(vatTotal());
        }

        private String linesAsJson() {
            return lines.stream().map(Line::toJson).collect(Collectors.joining(",", "[", "]"));
        }
    }

    @Override
    public String name() {
        return "Invoices";
    }

    @Override
    public Summary run(Database database) throws SQLException {
        var today = LocalDate.now(POLAND);
        var added = new ArrayList<String>();
        var existing = new ArrayList<String>();
        var skipped = new ArrayList<String>();
        for (var invoice : INVOICES) {
            var customer = invoice.customer().name();
            if (database.exists("select from app.invoice_list where id = ?", invoice.id())) {
                existing.add(customer);
                continue;
            }
            var obstacle = obstacle(database, invoice);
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
            database.write(procedures -> {
                procedures.actAs(Database.SYSTEM);
                create(procedures, invoice, orderVersion, buyer, today);
            });
            added.add(numberOf(database, invoice) + " " + customer);
        }
        return new Summary(added, existing, skipped);
    }

    /**
     * The API would refuse such an invoice too. An order may have a customer who is inactive now.
     */
    private static Optional<String> obstacle(Database database, Invoice invoice)
            throws SQLException {
        if (invoice.order() == null) {
            return database.exists(
                            "select from app.customer_list where id = ? and active",
                            invoice.customer().id())
                    ? Optional.empty()
                    : Optional.of("no such active customer");
        }
        return database.exists(
                        """
                        select from app.order_list
                        where id = ? and status <> 'cancelled' and invoice_id is null
                        """,
                        invoice.order().id())
                ? Optional.empty()
                : Optional.of("no such order to invoice");
    }

    private static void create(
            Procedures procedures,
            Invoice invoice,
            Object orderVersion,
            Object[] buyer,
            LocalDate today)
            throws SQLException {
        var issued = today.minusDays(invoice.daysAgo());
        procedures.call(
                "call app.invoice_create(?, ?, ?, 'PL', ?, 'PLN', ?, ?, ?, ?::jsonb)",
                invoice.id(),
                invoice.order() == null ? null : invoice.order().id(),
                invoice.customer().id(),
                issued.plusDays(DAYS_TO_PAY),
                invoice.netTotal(),
                invoice.vatTotal(),
                invoice.grossTotal(),
                invoice.linesAsJson());
        if (invoice.order() != null) {
            procedures.call("call app.order_invoiced(?, ?)", invoice.order().id(), orderVersion);
        }
        switch (invoice.status()) {
            case DRAFT -> {}
            case SENT -> send(procedures, invoice, buyer, issued);
            case PAID -> {
                send(procedures, invoice, buyer, issued);
                procedures.call("call app.invoice_pay(?, ?)", invoice.id(), 2L);
            }
            case CANCELLED -> {
                send(procedures, invoice, buyer, issued);
                procedures.call("call app.invoice_cancel(?, ?)", invoice.id(), 2L);
            }
        }
    }

    private static void send(
            Procedures procedures, Invoice invoice, Object[] buyer, LocalDate issued)
            throws SQLException {
        var parameters = new ArrayList<>();
        parameters.add(invoice.id());
        parameters.add(issued);
        parameters.addAll(Arrays.asList(buyer));
        parameters.add(invoice.netTotal());
        parameters.add(invoice.vatTotal());
        parameters.add(invoice.grossTotal());
        parameters.add(invoice.linesAsJson());
        procedures.call(
                "call app.invoice_send(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, null, null, null, ?, ?, ?, ?::jsonb, 1, null)",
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
                            new BigDecimal(vat[lines.size()])));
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
                new BigDecimal(vat));
    }
}
