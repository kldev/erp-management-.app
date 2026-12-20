package erp.shared.adapter.db;

import com.zaxxer.hikari.HikariDataSource;
import erp.shared.application.Actor;
import erp.shared.application.RefusedException;
import erp.shared.application.WriteSession;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class JdbcWriteSession implements WriteSession {

    private final JdbcClient db;
    private final DatabaseRefusals refusals;
    private final TransactionTemplate transaction;

    JdbcWriteSession(
            @Qualifier("writeJdbc") JdbcClient db,
            @Qualifier("writeDataSource") HikariDataSource writeDataSource,
            DatabaseRefusals refusals) {
        this.db = db;
        this.refusals = refusals;
        // Not a bean on purpose: @Transactional must always mean the read pool.
        this.transaction = new TransactionTemplate(new JdbcTransactionManager(writeDataSource));
    }

    @Override
    public <T> T execute(Supplier<T> work) {
        var actor = Actor.current();
        try {
            return transaction.execute(_ -> {
                // "true" limits the setting to this transaction, so the pooled
                // connection does not carry the actor to the next one.
                db.sql("select set_config('erp.actor_id', ?, true)")
                        .param(actor.id().toString())
                        .query()
                        .singleValue();
                return work.get();
            });
        } catch (DataAccessException e) {
            // The transaction is already rolled back here.
            var refusal = refusals.find(e);
            if (refusal.isPresent()) {
                throw new RefusedException(refusal.get(), e);
            }
            throw e;
        }
    }
}
