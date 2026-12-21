package erp.seed;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Made-up goods: enough for a second page of the list, with every VAT category and status. */
class CatalogSeed implements SeedStep {

    static final List<Category> CATEGORIES =
            List.of(
                    active(1, "Lampy"),
                    active(2, "Krzesła"),
                    active(3, "Artykuły biurowe"),
                    active(4, "Książki"),
                    active(5, "Bezpieczeństwo"),
                    // Withdrawn from the offer together with its products.
                    new Category(id(200 + 6), "Dywany", false));

    static final List<Product> PRODUCTS =
            List.of(
                    product(1, 1, "LMP-001", "Lampa biurkowa", "129.99", "80.00", "standard", 20),
                    product(2, 1, "LMP-002", "Lampa stojąca", "349.00", "210.00", "standard", 5),
                    product(3, 1, "LMP-003", "Lampa sufitowa", "219.50", "131.70", "standard", 8),
                    product(4, 1, "LMP-004", "Świetlówka 18 W", "14.99", "7.20", "standard", 0)
                            .withdrawn(),
                    product(
                            5,
                            2,
                            "KRZ-001",
                            "Krzesło obrotowe",
                            "599.00",
                            "380.00",
                            "standard",
                            10),
                    product(
                            6,
                            2,
                            "KRZ-002",
                            "Fotel gabinetowy",
                            "1249.99",
                            "810.00",
                            "standard",
                            3),
                    product(7, 2, "KRZ-003", "Krzesło składane", "89.90", "48.50", "standard", 25),
                    product(
                            8,
                            2,
                            "KRZ-004",
                            "Taboret warsztatowy",
                            "159.00",
                            "92.00",
                            "standard",
                            6),
                    product(
                            9,
                            3,
                            "BIU-001",
                            "Papier A4, 500 arkuszy",
                            "21.99",
                            "14.30",
                            "standard",
                            200),
                    product(
                            10,
                            3,
                            "BIU-002",
                            "Długopis niebieski",
                            "2.49",
                            "0.85",
                            "standard",
                            500),
                    product(11, 3, "BIU-003", "Segregator A4", "11.90", "6.10", "standard", 80),
                    product(12, 3, "BIU-004", "Zszywacz", "34.50", "19.99", "standard", 15),
                    product(
                            13,
                            4,
                            "KSI-001",
                            "Podstawy magazynowania",
                            "64.90",
                            "41.00",
                            "super_reduced",
                            10),
                    product(
                            14,
                            4,
                            "KSI-002",
                            "Księgowość w małej firmie",
                            "79.00",
                            "52.50",
                            "super_reduced",
                            10),
                    product(
                            15,
                            4,
                            "KSI-003",
                            "Sztuka sprzedaży",
                            "49.90",
                            "30.00",
                            "super_reduced",
                            5),
                    product(
                            16,
                            4,
                            "KSI-004",
                            "Atlas samochodowy Polski",
                            "39.99",
                            "24.80",
                            "super_reduced",
                            0),
                    product(
                            17,
                            5,
                            "BEZ-001",
                            "Apteczka zakładowa",
                            "189.00",
                            "118.00",
                            "reduced",
                            10),
                    product(
                            18,
                            5,
                            "BEZ-002",
                            "Gaśnica proszkowa 6 kg",
                            "239.00",
                            "155.00",
                            "standard",
                            12),
                    product(19, 5, "BEZ-003", "Kamizelka ratunkowa", "319.00", "204.00", "zero", 4),
                    product(20, 5, "BEZ-004", "Bandaż elastyczny", "8.99", "4.10", "reduced", 60),
                    product(
                            21,
                            6,
                            "DYW-001",
                            "Dywan wełniany 160 × 230 cm",
                            "899.00",
                            "560.00",
                            "standard",
                            0),
                    product(
                            22,
                            6,
                            "DYW-002",
                            "Chodnik korytarzowy",
                            "279.00",
                            "165.00",
                            "standard",
                            0),
                    product(
                            23,
                            6,
                            "DYW-003",
                            "Wycieraczka gumowa",
                            "59.90",
                            "31.40",
                            "standard",
                            0),
                    product(
                            24,
                            6,
                            "DYW-004",
                            "Mata pod krzesło",
                            "119.00",
                            "68.00",
                            "standard",
                            0));

    record Category(UUID id, String name, boolean active) {}

    record Product(
            UUID id,
            UUID categoryId,
            String sku,
            String name,
            BigDecimal price,
            BigDecimal cost,
            String vatCategory,
            int lowStockThreshold,
            boolean active) {

        Product withdrawn() {
            return new Product(
                    id, categoryId, sku, name, price, cost, vatCategory, lowStockThreshold, false);
        }
    }

    @Override
    public String name() {
        return "Catalog";
    }

    @Override
    public Summary run(Database database) throws SQLException {
        var added = new ArrayList<String>();
        var existing = new ArrayList<String>();
        for (var category : CATEGORIES) {
            add(database, category, added, existing);
        }
        return new Summary(added, existing);
    }

    /** With its products in one transaction, so a failure never leaves a category half filled. */
    private static void add(
            Database database, Category category, List<String> added, List<String> existing)
            throws SQLException {
        // By the identifier first, because somebody may have changed the name.
        var found =
                database.findId(
                        """
                        select id from app.category_list where id = ? or lower(name) = lower(?)
                        order by id = ? desc
                        """,
                        category.id(),
                        category.name(),
                        category.id());
        var missing = new ArrayList<Product>();
        for (var product : PRODUCTS) {
            if (!product.categoryId().equals(category.id())) {
                continue;
            }
            if (exists(database, product)) {
                existing.add(product.sku());
            } else {
                missing.add(product);
            }
        }
        // The products go to the category that somebody else has created with this name.
        var categoryId = found.orElse(category.id());
        database.write(procedures -> {
            procedures.actAs(Database.SYSTEM);
            if (found.isEmpty()) {
                procedures.call("call app.category_create(?, ?)", categoryId, category.name());
            }
            for (var product : missing) {
                create(procedures, product, categoryId);
            }
            // Last, because a new product needs an active category.
            if (found.isEmpty() && !category.active()) {
                procedures.call("call app.category_set_active(?, ?, false)", categoryId, 1L);
            }
        });
        (found.isEmpty() ? added : existing).add(category.name());
        missing.forEach(product -> added.add(product.sku() + " " + product.name()));
    }

    /** By the identifier too, because somebody may have changed the SKU. */
    private static boolean exists(Database database, Product product) throws SQLException {
        return database.exists(
                "select from app.product_list where id = ? or lower(sku) = lower(?)",
                product.id(),
                product.sku());
    }

    private static void create(Procedures procedures, Product product, UUID categoryId)
            throws SQLException {
        procedures.call(
                "call app.product_create(?, ?, ?, '', ?, ?, 'PLN', ?, 'PLN', ?, ?)",
                product.id(),
                product.sku(),
                product.name(),
                categoryId,
                product.price(),
                product.cost(),
                product.vatCategory(),
                product.lowStockThreshold());
        if (!product.active()) {
            procedures.call("call app.product_set_active(?, ?, false)", product.id(), 1L);
        }
    }

    private static Category active(int number, String name) {
        return new Category(id(200 + number), name, true);
    }

    private static Product product(
            int number,
            int category,
            String sku,
            String name,
            String price,
            String cost,
            String vatCategory,
            int lowStockThreshold) {
        return new Product(
                id(300 + number),
                id(200 + category),
                sku,
                name,
                new BigDecimal(price),
                new BigDecimal(cost),
                vatCategory,
                lowStockThreshold,
                true);
    }

    /** The identifiers never change, so other sample data can point at these goods. */
    private static UUID id(int number) {
        return UUID.fromString("00000000-0000-7000-8000-%012d".formatted(number));
    }
}
