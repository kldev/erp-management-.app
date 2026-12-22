package erp.seed;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Made-up people: one for each role, one with two roles and one blocked. A large purchase has to be
 * approved by somebody else than its author, so two of them buy.
 */
class AccountsSeed implements SeedStep {

    /** The same cost as in the API. */
    private static final int PASSWORD_STRENGTH = 12;

    /** The administrator goes first: blocking requires that an active one stays. */
    static final List<Person> PEOPLE =
            List.of(
                    person(1, "Anna Zięba", "anna.zieba", State.READY, "administrator"),
                    person(2, "Piotr Wrona", "piotr.wrona", State.READY, "sales"),
                    person(3, "Olga Sowa", "olga.sowa", State.READY, "warehouse"),
                    person(4, "Jan Bielecki", "jan.bielecki", State.READY, "purchasing"),
                    person(5, "Ewa Nowak", "ewa.nowak", State.READY, "finance"),
                    person(6, "Zofia Lis", "zofia.lis", State.TEMPORARY_PASSWORD, "hr"),
                    person(7, "Marek Dudek", "marek.dudek", State.READY, "sales", "finance"),
                    person(8, "Tomasz Gil", "tomasz.gil", State.BLOCKED, "warehouse"),
                    person(9, "Adam Król", "adam.krol", State.READY, "purchasing"));

    enum State {
        /** Can sign in with the common password at once. */
        READY,
        /** Has to change the common password after signing in. */
        TEMPORARY_PASSWORD,
        BLOCKED
    }

    record Person(UUID id, String name, String email, State state, List<String> roles) {}

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(PASSWORD_STRENGTH);
    private final String password;

    AccountsSeed(String password) {
        this.password = password;
    }

    @Override
    public String name() {
        return "Accounts";
    }

    @Override
    public Summary run(Database database) throws SQLException {
        var added = new ArrayList<String>();
        var existing = new ArrayList<String>();
        for (var person : PEOPLE) {
            if (exists(database, person)) {
                existing.add(person.email());
            } else {
                add(database, person);
                added.add(person.email());
            }
        }
        return new Summary(added, existing);
    }

    /** By the identifier too, because somebody may have changed the e-mail. */
    private static boolean exists(Database database, Person person) throws SQLException {
        return database.exists(
                "select from app.account_list where id = ? or lower(email) = lower(?)",
                person.id(),
                person.email());
    }

    private void add(Database database, Person person) throws SQLException {
        // Hashing takes long, so it is done before the transaction.
        var hash = encoder.encode(password);
        var firstHash =
                person.state() == State.READY ? encoder.encode(UUID.randomUUID().toString()) : hash;
        database.write(procedures -> {
            procedures.actAs(Database.SYSTEM);
            procedures.call(
                    "call app.account_create(?, ?, ?, ?, ?)",
                    person.id(),
                    person.email(),
                    person.name(),
                    firstHash,
                    person.roles().toArray(String[]::new));
            switch (person.state()) {
                case READY -> changeOwnPassword(procedures, person, firstHash, hash);
                case BLOCKED -> procedures.call("call app.account_block(?, ?)", person.id(), 1L);
                case TEMPORARY_PASSWORD -> {}
            }
        });
    }

    /** A new account always has a temporary password, and only its owner can end that. */
    private static void changeOwnPassword(
            Procedures procedures, Person person, String oldHash, String newHash)
            throws SQLException {
        procedures.actAs(person.id());
        var changed =
                procedures.call(
                        "call app.account_password_change(?, ?, null, null)", oldHash, newHash);
        if (!Boolean.TRUE.equals(changed)) {
            throw new IllegalStateException("The password of " + person.email() + " is the same");
        }
    }

    private static Person person(
            int number, String name, String login, State state, String... roles) {
        // The identifiers never change, so other sample data can point at these people.
        var id = UUID.fromString("00000000-0000-7000-8000-%012d".formatted(100 + number));
        return new Person(id, name, login + "@example.com", state, List.of(roles));
    }
}
