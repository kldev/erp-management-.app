package erp.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.ErpApplication;
import erp.probe.application.ProbeDocuments;
import erp.probe.domain.ProbeDocument;
import erp.probe.domain.ProbeStatus;
import erp.testing.DatabaseSupport;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ReadModelIT extends DatabaseSupport {

    @Autowired ProbeDocuments documents;

    /** Injected by type, so there must be only one: the one behind @Transactional. */
    @Autowired PlatformTransactionManager transactions;

    @Test
    void readsFromTheView() {
        var id = addDocument("D-1", "approved");

        assertThat(documents.find(id))
                .contains(new ProbeDocument(id, "D-1", ProbeStatus.APPROVED, 1));
    }

    @Test
    void filtersAndTellsWhetherThereIsMore() {
        addDocument("D-3", "draft");
        addDocument("D-1", "draft");
        addDocument("D-2", "approved");
        addDocument("D-4", "draft");

        var first = documents.list(ProbeStatus.DRAFT, 0, 2);
        var second = documents.list(ProbeStatus.DRAFT, 1, 2);

        assertThat(first.items()).extracting(ProbeDocument::number).containsExactly("D-1", "D-3");
        assertThat(first.hasMore()).isTrue();
        assertThat(second.items()).extracting(ProbeDocument::number).containsExactly("D-4");
        assertThat(second.hasMore()).isFalse();
        assertThat(documents.list(null, 0, 10).items()).hasSize(4);
    }

    @Test
    void plainTransactionUsesTheReader() {
        var user =
                new TransactionTemplate(transactions)
                        .execute(_ -> reader().sql("select user").query(String.class).single());

        assertThat(user).isEqualTo("erp_reader");
    }

    @Test
    void readerCannotWrite() {
        var id = addDocument("D-1", "draft");

        for (var sql :
                new String[] {
                    "call app.probe_document_rename('%s', 1, 'D-2')".formatted(id),
                    "update app.probe_document_list set number = 'D-2'",
                    "update app.probe_document set number = 'D-2'",
                }) {
            // Even after turning off the read-only default, the privileges are missing.
            assertThatThrownBy(() ->
                            new TransactionTemplate(transactions)
                                    .execute(_ -> {
                                        reader().sql("set transaction read write").update();
                                        return reader().sql(sql).update();
                                    }))
                    .rootCause()
                    .hasMessageContaining("permission denied");
        }
        assertThat(numberOf(id)).isEqualTo("D-1");
    }

    @Test
    void entityThatDoesNotMatchTheViewStopsTheStart() {
        ADMIN.sql("alter view app.probe_document_list rename column status to state").update();
        try {
            var arguments =
                    Stream.concat(
                                    Stream.of("--server.port=0"),
                                    settings().entrySet().stream()
                                            .map(e -> "--" + e.getKey() + "=" + e.getValue()))
                            .toArray(String[]::new);
            assertThatThrownBy(() ->
                            new SpringApplicationBuilder(ErpApplication.class)
                                    .run(arguments)
                                    .close())
                    .hasStackTraceContaining("missing column [status]");
        } finally {
            ADMIN.sql("alter view app.probe_document_list rename column state to status").update();
        }
    }

    private JdbcClient reader() {
        return JdbcClient.create(readPool);
    }
}
