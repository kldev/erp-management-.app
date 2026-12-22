package erp.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import erp.probe.application.ProbeDocuments;
import erp.probe.application.ProbeStock;
import erp.probe.domain.ProbeDocument;
import erp.probe.domain.ProbeErrors;
import erp.probe.domain.ProbeStatus;
import erp.probe.domain.StockLine;
import erp.shared.application.Actor;
import erp.shared.application.RefusedException;
import erp.shared.application.WriteSession;
import erp.shared.domain.GeneralErrors;
import erp.testing.DatabaseSupport;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;

class WriteSessionIT extends DatabaseSupport {

    @Autowired WriteSession writeSession;
    @Autowired ProbeDocuments documents;
    @Autowired ProbeStock stock;

    @Autowired
    @Qualifier("writeJdbc")
    JdbcClient writeJdbc;

    @Test
    void savesTheActorAndReturnsTheNewVersion() {
        var id = addDocument("D-1", "draft");

        var version = asEwa(() -> documents.saveApproved(document(id), 1));

        assertThat(version).isEqualTo(2);
        assertThat(approvedBy(id)).isEqualTo(EWA);
    }

    @Test
    void staleVersionIsRefused() {
        var id = addDocument("D-1", "draft");

        var refused =
                catchThrowableOfType(
                        RefusedException.class,
                        () -> asEwa(() -> documents.saveApproved(document(id), 7)));

        assertThat(refused.refusal()).isEqualTo(GeneralErrors.STALE_VERSION);
    }

    @Test
    void refusalInTheSecondProcedureUndoesTheFirst() {
        var id = addDocument("D-1", "draft");
        addStock("chair", 1);

        var refused =
                catchThrowableOfType(
                        RefusedException.class,
                        () ->
                                asEwa(() -> {
                                    documents.saveRenamed(document(id), 1);
                                    stock.issue(List.of(new StockLine("chair", 2)));
                                    return true;
                                }));

        assertThat(refused.refusal()).isEqualTo(ProbeErrors.NOT_ENOUGH);
        assertThat(numberOf(id)).isEqualTo("D-1");
        assertThat(stockOf("chair")).isEqualTo(1);
    }

    @Test
    void exceptionInJavaUndoesTheProcedure() {
        var id = addDocument("D-1", "draft");

        assertThatIllegalStateException()
                .isThrownBy(() ->
                        asEwa(() -> {
                            documents.saveRenamed(document(id), 1);
                            throw new IllegalStateException("broken");
                        }));

        assertThat(numberOf(id)).isEqualTo("D-1");
    }

    @Test
    void withoutAnActorNothingStarts() {
        assertThatIllegalStateException()
                .isThrownBy(() -> writeSession.execute(() -> true))
                .withMessage("No actor in this scope");
    }

    @Test
    void databaseRefusesAProcedureCalledOutsideASession() {
        var id = addDocument("D-1", "draft");

        assertThatThrownBy(() -> documents.saveApproved(document(id), 1))
                .isNotInstanceOf(RefusedException.class)
                .rootCause()
                .isInstanceOfSatisfying(
                        SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("ER001"));
    }

    @Test
    void actorDoesNotStayOnTheConnection() {
        record Seen(int connection, String actor) {}
        var query =
                "select pg_backend_pid() as connection,"
                        + " coalesce(current_setting('erp.actor_id', true), '') as actor";

        var inside = asEwa(() -> writeJdbc.sql(query).query(Seen.class).single());
        var after = writeJdbc.sql(query).query(Seen.class).single();

        assertThat(inside.actor()).isEqualTo(EWA.toString());
        // The same connection, otherwise the check would prove nothing.
        assertThat(after).isEqualTo(new Seen(inside.connection(), ""));
    }

    private <T> T asEwa(Supplier<T> work) {
        return Actor.<T, RuntimeException>callAs(
                new Actor(EWA, Set.of()), () -> writeSession.execute(work));
    }

    private static ProbeDocument document(UUID id) {
        return new ProbeDocument(id, "D-2", ProbeStatus.DRAFT, 1);
    }

    private static UUID approvedBy(UUID id) {
        return ADMIN.sql("select approved_by from app.probe_document where id = ?")
                .param(id)
                .query(UUID.class)
                .single();
    }
}
