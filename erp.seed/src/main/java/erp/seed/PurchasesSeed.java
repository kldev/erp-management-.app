package erp.seed;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Purchases in every status, made by people and not by the system, because the rule about large
 * purchases is about people. Received goods come into stock the same way as in the API.
 */
class PurchasesSeed implements SeedStep {

    /** The API recognizes a repeated request by it. No request can have this one. */
    private static final String NO_DIGEST = "0".repeat(64);

    private static final AccountsSeed.Person JAN = person("Jan Bielecki");
    private static final AccountsSeed.Person ADAM = person("Adam Król");
    private static final AccountsSeed.Person OLGA = person("Olga Sowa");

    static final List<Purchase> PURCHASES =
            List.of(
                    purchase(
                            1,
                            "Światło",
                            ADAM,
                            ADAM,
                            Status.RECEIVED,
                            line("LMP-002", 20, "210.00", "4200.00"),
                            line("LMP-003", 30, "131.70", "3951.00")),
                    purchase(
                            2,
                            "Meble Podhale",
                            JAN,
                            ADAM,
                            Status.RECEIVED,
                            line("KRZ-001", 30, "380.00", "11400.00")),
                    purchase(
                            3,
                            "Meble Podhale",
                            ADAM,
                            null,
                            Status.CANCELLED,
                            line("KRZ-002", 5, "810.00", "4050.00")),
                    purchase(
                            4,
                            "Światło",
                            ADAM,
                            ADAM,
                            Status.APPROVED,
                            line("LMP-001", 100, "80.00", "8000.00")),
                    // So large that Jan has to wait for somebody else.
                    purchase(
                            5,
                            "Meble Podhale",
                            JAN,
                            null,
                            Status.SUBMITTED,
                            line("KRZ-001", 40, "380.00", "15200.00")),
                    purchase(
                            6,
                            "Papier Hurt",
                            ADAM,
                            null,
                            Status.DRAFT,
                            line("BIU-003", 200, "6.10", "1220.00"),
                            line("BIU-004", 50, "19.99", "999.50")),
                    // Also too large for Jan alone, but only after it is converted to PLN.
                    purchase(
                                    7,
                                    "Nordlicht Leuchten GmbH",
                                    JAN,
                                    null,
                                    Status.SUBMITTED,
                                    line("LMP-001", 100, "30.00", "3000.00"))
                            .boughtInEuro());

    enum Status {
        DRAFT,
        SUBMITTED,
        APPROVED,
        RECEIVED,
        CANCELLED
    }

    /** The net amount is written down here, and a test counts it again. */
    record Line(CatalogSeed.Product product, int quantity, BigDecimal unitCost, BigDecimal net) {

        /** Under the names that the procedure reads. No sample text needs escaping. */
        private String toJson() {
            return """
            {"product_id":"%s","sku":"%s","product_name":"%s","vat_category":"%s",\
            "quantity":%d,"unit_cost":%s,"net":%s}\
            """
                    .formatted(
                            product.id(),
                            product.sku(),
                            product.name(),
                            product.vatCategory(),
                            quantity,
                            unitCost,
                            net);
        }
    }

    /** The approver is null when nobody has approved it. */
    record Purchase(
            UUID id,
            SuppliersSeed.Supplier supplier,
            AccountsSeed.Person author,
            AccountsSeed.Person approver,
            Status status,
            boolean inEuro,
            List<Line> lines) {

        Purchase boughtInEuro() {
            return new Purchase(id, supplier, author, approver, status, true, lines);
        }

        BigDecimal netTotal() {
            return lines.stream().map(Line::net).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    @Override
    public String name() {
        return "Purchases";
    }

    @Override
    public Summary run(Database database) throws SQLException {
        var added = new ArrayList<String>();
        var existing = new ArrayList<String>();
        var skipped = new ArrayList<String>();
        var today = ExchangeRate.today(database);
        for (var purchase : PURCHASES) {
            var supplier = purchase.supplier().name();
            if (database.exists(
                    "select from app.purchase_order_list where id = ?", purchase.id())) {
                existing.add(supplier);
                continue;
            }
            var obstacle = obstacle(database, purchase, today.isPresent());
            if (obstacle.isPresent()) {
                skipped.add("Purchase from " + supplier + ": " + obstacle.get());
                continue;
            }
            database.write(procedures -> {
                var rate = purchase.inEuro() ? today.orElseThrow() : null;
                added.add(create(procedures, purchase, rate) + " " + supplier);
            });
        }
        return new Summary(added, existing, skipped);
    }

    /** Somebody may have worked on the data before. The API would refuse such a purchase too. */
    private static Optional<String> obstacle(Database database, Purchase purchase, boolean hasRate)
            throws SQLException {
        if (!database.exists(
                "select from app.supplier_list where id = ? and active",
                purchase.supplier().id())) {
            return Optional.of("no such active supplier");
        }
        for (var line : purchase.lines()) {
            if (!database.exists(
                    "select from app.product_list where id = ? and active", line.product().id())) {
                return Optional.of("no such active product " + line.product().sku());
            }
        }
        var people = new ArrayList<>(List.of(purchase.author()));
        if (purchase.approver() != null) {
            people.add(purchase.approver());
        }
        if (purchase.status() == Status.RECEIVED) {
            people.add(OLGA);
        }
        for (var person : people) {
            if (!database.exists(
                    """
                    select from app.account_list
                    where id = ? and status = 'active' and ? = any (roles)
                    """,
                    person.id(),
                    person.roles().getFirst())) {
                return Optional.of(
                        "%s does not work in %s"
                                .formatted(person.name(), person.roles().getFirst()));
            }
        }
        return purchase.inEuro() && !hasRate ? Optional.of(ExchangeRate.MISSING) : Optional.empty();
    }

    /** Returns the number of the purchase. The rate is null in PLN. */
    private static String create(Procedures procedures, Purchase purchase, ExchangeRate rate)
            throws SQLException {
        procedures.actAs(purchase.author().id());
        var number =
                (String)
                        procedures.call(
                                "call app.purchase_order_create(?, ?, ?, ?, ?, ?, ?::jsonb, null)",
                                purchase.id(),
                                // The key of the request, which is never sent again.
                                purchase.id(),
                                NO_DIGEST,
                                purchase.supplier().id(),
                                purchase.inEuro() ? "EUR" : "PLN",
                                purchase.netTotal(),
                                purchase.lines().stream()
                                        .map(Line::toJson)
                                        .collect(Collectors.joining(",", "[", "]")));
        switch (purchase.status()) {
            case DRAFT -> {}
            case SUBMITTED -> submit(procedures, purchase, rate);
            case APPROVED -> approve(procedures, purchase, rate);
            case RECEIVED -> {
                approve(procedures, purchase, rate);
                receive(procedures, purchase, number);
            }
            case CANCELLED -> {
                submit(procedures, purchase, rate);
                procedures.call("call app.purchase_order_cancel(?, ?)", purchase.id(), 2L);
            }
        }
        return number;
    }

    private static void submit(Procedures procedures, Purchase purchase, ExchangeRate rate)
            throws SQLException {
        procedures.call(
                "call app.purchase_order_submit(?, ?, ?, ?, ?)",
                purchase.id(),
                rate == null ? null : rate.rate(),
                rate == null ? null : rate.table(),
                rate == null ? null : rate.publishedOn(),
                1L);
    }

    private static void approve(Procedures procedures, Purchase purchase, ExchangeRate rate)
            throws SQLException {
        submit(procedures, purchase, rate);
        procedures.actAs(purchase.approver().id());
        procedures.call("call app.purchase_order_approve(?, ?)", purchase.id(), 2L);
    }

    private static void receive(Procedures procedures, Purchase purchase, String number)
            throws SQLException {
        procedures.actAs(OLGA.id());
        procedures.call("call app.purchase_order_receive(?, ?)", purchase.id(), 3L);
        var lines = purchase.lines();
        procedures.call(
                "call app.stock_receive('purchase_order', ?, ?, ?, ?, ?)",
                purchase.id(),
                number,
                lines.stream().map(_ -> UUID.randomUUID()).toArray(UUID[]::new),
                lines.stream().map(line -> line.product().id()).toArray(UUID[]::new),
                lines.stream().map(Line::quantity).toArray(Integer[]::new));
    }

    private static Purchase purchase(
            int number,
            String supplierName,
            AccountsSeed.Person author,
            AccountsSeed.Person approver,
            Status status,
            Line... lines) {
        var supplier =
                SuppliersSeed.SUPPLIERS.stream()
                        .filter(other -> other.name().equals(supplierName))
                        .findFirst()
                        .orElseThrow();
        return new Purchase(
                CatalogSeed.id(900 + number),
                supplier,
                author,
                approver,
                status,
                false,
                List.of(lines));
    }

    private static Line line(String sku, int quantity, String unitCost, String net) {
        var product =
                CatalogSeed.PRODUCTS.stream()
                        .filter(other -> other.sku().equals(sku))
                        .findFirst()
                        .orElseThrow();
        return new Line(product, quantity, new BigDecimal(unitCost), new BigDecimal(net));
    }

    private static AccountsSeed.Person person(String name) {
        return AccountsSeed.PEOPLE.stream()
                .filter(other -> other.name().equals(name))
                .findFirst()
                .orElseThrow();
    }
}
