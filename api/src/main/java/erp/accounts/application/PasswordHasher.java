package erp.accounts.application;

/** Port. Slow on purpose, so never call it while holding a database connection. */
public interface PasswordHasher {

    String hash(String password);

    /** Takes the same time without a hash, so the answer does not reveal which accounts exist. */
    boolean matches(String password, String hashOrNull);
}
