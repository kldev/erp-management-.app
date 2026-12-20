package erp.accounts.application;

import erp.accounts.domain.Account;
import erp.accounts.domain.AccountDetails;
import erp.accounts.domain.AccountStatus;
import erp.accounts.domain.Role;
import erp.shared.application.Chunk;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Port. Methods that change data need an open write session. The ones with a version return the new
 * one.
 */
public interface Accounts {

    /** A null field means no filter. The text is a part of the name or e-mail. */
    record Filter(String text, AccountStatus status, Role role) {}

    Optional<Account> find(UUID id);

    Chunk<Account> list(Filter filter, int page, int size);

    boolean anyExists();

    void create(UUID id, AccountDetails details, String passwordHash, Set<Role> roles);

    /** Does nothing when any account exists, also when two instances start together. */
    boolean createFirst(UUID id, AccountDetails details, String passwordHash);

    long saveDetails(Account account, long expectedVersion);

    long saveRoles(Account account, long expectedVersion);

    /** Ends all sessions of the account too. */
    long block(UUID id, long expectedVersion);

    long unblock(UUID id, long expectedVersion);

    /** Ends all sessions of the account too. */
    long saveTemporaryPassword(UUID id, long expectedVersion, String passwordHash);

    /** Empty while signing in is suspended after wrong passwords. */
    Optional<String> ownPasswordHash();

    /** Ends other sessions of the actor. False when the password changed in the meantime. */
    boolean changeOwnPassword(String oldHash, String newHash, String currentSessionKey);
}
