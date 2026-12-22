package erp.seed;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Made-up companies that we buy from. Their tax numbers are like the ones of the customers. */
class SuppliersSeed implements SeedStep {

    static final List<Supplier> SUPPLIERS =
            List.of(
                    supplier(
                            1,
                            "Światło",
                            "PL",
                            "0001000717",
                            "hurt@swiatlo.example.com",
                            "+48 32 000 00 01",
                            "Fabryczna 6",
                            "40-611",
                            "Katowice"),
                    supplier(
                            2,
                            "Meble Podhale",
                            "PL",
                            "0001000723",
                            "zamowienia@meblepodhale.example.com",
                            "+48 18 000 00 02",
                            "Tartaczna 18",
                            "34-400",
                            "Nowy Targ"),
                    supplier(
                            3,
                            "Papier Hurt",
                            "PL",
                            "0001000746",
                            "biuro@papierhurt.example.com",
                            "",
                            "Drukarska 3",
                            "90-032",
                            "Łódź"),
                    supplier(
                            4,
                            "Nordlicht Leuchten GmbH",
                            "DE",
                            "000000804",
                            "vertrieb@nordlicht.example.com",
                            "+49 40 000 004",
                            "Speicherweg 9",
                            "20457",
                            "Hamburg"),
                    supplier(
                                    5,
                                    "Dywany Wschód",
                                    "PL",
                                    "0001000752",
                                    "",
                                    "+48 85 000 00 05",
                                    "Tkacka 27",
                                    "15-001",
                                    "Białystok")
                            .withdrawn());

    /** The address is in the country of the tax number. */
    record Supplier(
            UUID id,
            String name,
            String country,
            String taxNumber,
            String email,
            String phone,
            String street,
            String postalCode,
            String city,
            boolean active) {

        Supplier withdrawn() {
            return new Supplier(
                    id, name, country, taxNumber, email, phone, street, postalCode, city, false);
        }
    }

    @Override
    public String name() {
        return "Suppliers";
    }

    @Override
    public Summary run(Database database) throws SQLException {
        var added = new ArrayList<String>();
        var existing = new ArrayList<String>();
        for (var supplier : SUPPLIERS) {
            if (exists(database, supplier)) {
                existing.add(supplier.name());
                continue;
            }
            database.write(procedures -> {
                procedures.actAs(Database.SYSTEM);
                create(procedures, supplier);
            });
            added.add(supplier.name());
        }
        return new Summary(added, existing);
    }

    /** By the tax number too, because somebody may have added the same company. */
    private static boolean exists(Database database, Supplier supplier) throws SQLException {
        return database.exists(
                "select from app.supplier_list where id = ? or (tax_country = ? and tax_number = ?)",
                supplier.id(),
                supplier.country(),
                supplier.taxNumber());
    }

    private static void create(Procedures procedures, Supplier supplier) throws SQLException {
        procedures.call(
                "call app.supplier_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                supplier.id(),
                supplier.name(),
                supplier.country(),
                supplier.taxNumber(),
                supplier.email(),
                supplier.phone(),
                supplier.street(),
                supplier.postalCode(),
                supplier.city(),
                supplier.country());
        if (!supplier.active()) {
            procedures.call("call app.supplier_set_active(?, ?, false)", supplier.id(), 1L);
        }
    }

    private static Supplier supplier(
            int number,
            String name,
            String country,
            String taxNumber,
            String email,
            String phone,
            String street,
            String postalCode,
            String city) {
        return new Supplier(
                CatalogSeed.id(800 + number),
                name,
                country,
                taxNumber,
                email,
                phone,
                street,
                postalCode,
                city,
                true);
    }
}
