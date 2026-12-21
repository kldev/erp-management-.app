package erp.seed;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Made-up companies and persons, also from abroad. The tax numbers only have a correct format. They
 * start with zeros, so that they do not look like real ones.
 */
class CustomersSeed implements SeedStep {

    static final List<Customer> CUSTOMERS =
            List.of(
                    company(
                            1,
                            "Biuro Plus",
                            "PL",
                            "0001000114",
                            "zamowienia@biuroplus.example.com",
                            "+48 12 000 00 01",
                            "Długa 14",
                            "31-147",
                            "Kraków"),
                    company(
                            2,
                            "Szkoła Językowa Lingua",
                            "PL",
                            "0001000226",
                            "sekretariat@lingua.example.com",
                            "+48 22 000 00 02",
                            "Lipowa 3",
                            "00-316",
                            "Warszawa"),
                    company(
                            3,
                            "Hotel Pod Łabędziem",
                            "PL",
                            "0001000344",
                            "recepcja@labedz.example.com",
                            "+48 58 000 00 03",
                            "Nadmorska 21",
                            "81-731",
                            "Sopot"),
                    company(
                            4,
                            "Pracownia Architektoniczna Żuraw",
                            "PL",
                            "0001000456",
                            "biuro@zuraw.example.com",
                            "",
                            "Stoczniowa 8/2",
                            "80-873",
                            "Gdańsk"),
                    company(
                            5,
                            "Magazyn Północ",
                            "PL",
                            "0001000568",
                            "",
                            "+48 61 000 00 05",
                            "Składowa 40",
                            "61-888",
                            "Poznań"),
                    company(
                                    6,
                                    "Kancelaria Ćwik i Wspólnicy",
                                    "PL",
                                    "0001000686",
                                    "kancelaria@cwik.example.com",
                                    "+48 71 000 00 06",
                                    "Rynek 5",
                                    "50-106",
                                    "Wrocław")
                            .withdrawn(),
                    company(
                            7,
                            "Bürobedarf Nord GmbH",
                            "DE",
                            "000000071",
                            "einkauf@buerobedarf.example.com",
                            "+49 30 000 007",
                            "Hafenstraße 12",
                            "10115",
                            "Berlin"),
                    company(
                            8,
                            "Bureau Central SA",
                            "BE",
                            "0000000196",
                            "achats@bureaucentral.example.com",
                            "+32 2 000 00 08",
                            "Rue du Marché 7",
                            "1000",
                            "Bruxelles"),
                    person(
                            9,
                            "Łukasz Żak",
                            "lukasz.zak@example.com",
                            "+48 600 000 009",
                            "Ogrodowa 17/4",
                            "30-002",
                            "Kraków",
                            "PL"),
                    person(
                            10,
                            "Maria Ostrowska",
                            "maria.ostrowska@example.com",
                            "",
                            "Polna 2",
                            "20-001",
                            "Lublin",
                            "PL"),
                    person(
                            11,
                            "Stanisław Gajda",
                            "",
                            "+48 600 000 011",
                            "Leśna 9",
                            "40-001",
                            "Katowice",
                            "PL"),
                    person(
                            12,
                            "Emma Peeters",
                            "emma.peeters@example.com",
                            "+32 470 00 00 12",
                            "Kerkstraat 31",
                            "2000",
                            "Antwerpen",
                            "BE"));

    /** A person has no tax number. */
    record Customer(
            UUID id,
            String kind,
            String name,
            String taxCountry,
            String taxNumber,
            String email,
            String phone,
            String street,
            String postalCode,
            String city,
            String country,
            boolean active) {

        Customer withdrawn() {
            return new Customer(
                    id,
                    kind,
                    name,
                    taxCountry,
                    taxNumber,
                    email,
                    phone,
                    street,
                    postalCode,
                    city,
                    country,
                    false);
        }
    }

    @Override
    public String name() {
        return "Customers";
    }

    @Override
    public Summary run(Database database) throws SQLException {
        var added = new ArrayList<String>();
        var existing = new ArrayList<String>();
        for (var customer : CUSTOMERS) {
            if (exists(database, customer)) {
                existing.add(customer.name());
                continue;
            }
            database.write(procedures -> {
                procedures.actAs(Database.SYSTEM);
                create(procedures, customer);
            });
            added.add(customer.name());
        }
        return new Summary(added, existing);
    }

    /** By the tax number too, because somebody may have added the same company. */
    private static boolean exists(Database database, Customer customer) throws SQLException {
        return database.exists(
                "select from app.customer_list where id = ? or (tax_country = ? and tax_number = ?)",
                customer.id(),
                customer.taxCountry(),
                customer.taxNumber());
    }

    private static void create(Procedures procedures, Customer customer) throws SQLException {
        procedures.call(
                "call app.customer_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                customer.id(),
                customer.kind(),
                customer.name(),
                customer.taxCountry(),
                customer.taxNumber(),
                customer.email(),
                customer.phone(),
                customer.street(),
                customer.postalCode(),
                customer.city(),
                customer.country());
        if (!customer.active()) {
            procedures.call("call app.customer_set_active(?, ?, false)", customer.id(), 1L);
        }
    }

    /** The address is in the country of the tax number. */
    private static Customer company(
            int number,
            String name,
            String country,
            String taxNumber,
            String email,
            String phone,
            String street,
            String postalCode,
            String city) {
        return new Customer(
                id(number),
                "company",
                name,
                country,
                taxNumber,
                email,
                phone,
                street,
                postalCode,
                city,
                country,
                true);
    }

    private static Customer person(
            int number,
            String name,
            String email,
            String phone,
            String street,
            String postalCode,
            String city,
            String country) {
        return new Customer(
                id(number),
                "person",
                name,
                null,
                null,
                email,
                phone,
                street,
                postalCode,
                city,
                country,
                true);
    }

    private static UUID id(int number) {
        return CatalogSeed.id(500 + number);
    }
}
