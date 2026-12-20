package erp.accounts.adapter.db;

import erp.accounts.application.Accounts;
import erp.accounts.domain.Account;
import erp.accounts.domain.AccountDetails;
import erp.accounts.domain.AccountStatus;
import erp.accounts.domain.Role;
import erp.shared.application.Chunk;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Reads from a view through JPA, writes with procedures through JDBC. */
@Component
class DbAccounts implements Accounts {

    private final AccountListView rows;
    private final JdbcClient db;

    DbAccounts(AccountListView rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
    }

    @Override
    public Optional<Account> find(UUID id) {
        return rows.findById(id).map(DbAccounts::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Chunk<Account> list(Filter filter, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by("name", "id"));
        var slice = rows.findBy(AccountListView.matching(filter), query -> query.slice(pageable));
        return new Chunk<>(
                slice.getContent().stream().map(DbAccounts::toDomain).toList(), slice.hasNext());
    }

    @Override
    public boolean anyExists() {
        return rows.exists((_, _, where) -> where.conjunction());
    }

    @Override
    public void create(UUID id, AccountDetails details, String passwordHash, Set<Role> roles) {
        db.sql("call app.account_create(?, ?, ?, ?, ?)")
                .params(id, details.email(), details.name(), passwordHash, codes(roles))
                .update();
    }

    @Override
    public boolean createFirst(UUID id, AccountDetails details, String passwordHash) {
        return db.sql("call app.account_create_first(?, ?, ?, ?, null)")
                .params(id, details.email(), details.name(), passwordHash)
                .query(Boolean.class)
                .single();
    }

    @Override
    public long saveDetails(Account account, long expectedVersion) {
        return newVersion(
                "call app.account_change(?, ?, ?, ?)",
                account.id(),
                expectedVersion,
                account.email(),
                account.name());
    }

    @Override
    public long saveRoles(Account account, long expectedVersion) {
        return newVersion(
                "call app.account_roles_set(?, ?, ?)",
                account.id(),
                expectedVersion,
                codes(account.roles()));
    }

    @Override
    public long block(UUID id, long expectedVersion) {
        return newVersion("call app.account_block(?, ?)", id, expectedVersion);
    }

    @Override
    public long unblock(UUID id, long expectedVersion) {
        return newVersion("call app.account_unblock(?, ?)", id, expectedVersion);
    }

    @Override
    public long saveTemporaryPassword(UUID id, long expectedVersion, String passwordHash) {
        return newVersion(
                "call app.account_password_set_temporary(?, ?, ?)",
                id,
                expectedVersion,
                passwordHash);
    }

    @Override
    public Optional<String> ownPasswordHash() {
        return Optional.ofNullable(
                db.sql("call app.account_password_hash(null)")
                        .query((row, _) -> new OwnHash(row.getString(1)))
                        .single()
                        .value());
    }

    @Override
    public boolean changeOwnPassword(String oldHash, String newHash, String currentSessionKey) {
        return db.sql("call app.account_password_change(?, ?, ?, null)")
                .params(oldHash, newHash, SessionKeyHash.of(currentSessionKey))
                .query(Boolean.class)
                .single();
    }

    /** The procedure always returns a row, but the value in it may be null. */
    private record OwnHash(String value) {}

    /** Procedures take the expected version and give back the new one in the same parameter. */
    private long newVersion(String call, Object... parameters) {
        return db.sql(call).params(parameters).query(Long.class).single();
    }

    private static String[] codes(Set<Role> roles) {
        return roles.stream().map(Role::code).sorted().toArray(String[]::new);
    }

    private static Account toDomain(AccountListRow row) {
        return new Account(
                row.id,
                row.email,
                row.name,
                AccountStatus.of(row.status).orElseThrow(),
                RoleCodes.toRoles(row.roles),
                row.mustChangePassword,
                row.version);
    }
}
