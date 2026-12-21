package erp.accounts.adapter.db;

import erp.accounts.application.Sessions;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Each call is one statement without an outer transaction, so it commits at once. */
@Component
class DbSessions implements Sessions {

    private final JdbcClient db;

    DbSessions(@Qualifier("writeJdbc") JdbcClient db) {
        this.db = db;
    }

    @Override
    public Optional<Candidate> findCandidate(String email) {
        var candidate =
                db.sql("call app.sign_in_start(?, null, null)")
                        .param(email)
                        .query((row, _) ->
                                new Candidate(
                                        row.getObject("p_account_id", UUID.class),
                                        row.getString("p_password_hash")))
                        .single();
        // A procedure always returns one row, so "not found" is a null identifier.
        return Optional.of(candidate).filter(found -> found.accountId() != null);
    }

    @Override
    public void wrongPassword(UUID accountId) {
        db.sql("call app.sign_in_failed(?)").param(accountId).update();
    }

    @Override
    public boolean open(Candidate candidate, String key) {
        return db.sql("call app.session_open(?, ?, ?, null)")
                .params(candidate.accountId(), candidate.passwordHash(), SessionKeyHash.of(key))
                .query(Boolean.class)
                .single();
    }

    @Override
    public Optional<Session> check(String key) {
        return db.sql("call app.session_check(?, null, null, null)")
                .param(SessionKeyHash.of(key))
                .query((row, _) -> {
                    var account = row.getObject("p_account_id", UUID.class);
                    return account == null
                            ? Optional.<Session>empty()
                            : Optional.of(
                                    new Session(
                                            account,
                                            RoleCodes.toRoles(
                                                    (String[]) row.getArray("p_roles").getArray()),
                                            row.getBoolean("p_must_change_password")));
                })
                .single();
    }

    @Override
    public void end(String key) {
        db.sql("call app.session_end(?)").param(SessionKeyHash.of(key)).update();
    }
}
