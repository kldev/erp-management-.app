package erp;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.DatabaseSupport;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Reads the rules about users from the catalog, so a new table or procedure is covered too. */
class DatabasePrivilegesIT extends DatabaseSupport {

    private static final String BROKEN_RULES =
            """
            with relations as (
                select c.oid, c.oid::regclass::text as name, c.relkind in ('v', 'm') as is_view
                from pg_class c
                join pg_namespace n on n.oid = c.relnamespace
                where c.relkind in ('r', 'p', 'v', 'm', 'f')
                  and n.nspname not in ('pg_catalog', 'information_schema', 'pg_toast')
            ), routines as (
                select p.*, p.oid::regprocedure::text as name
                from pg_proc p
                join pg_namespace n on n.oid = p.pronamespace
                where n.nspname not in ('pg_catalog', 'information_schema')
            )
            select 'erp_app has access to ' || name from relations
            where has_table_privilege('erp_app', oid, 'select, insert, update, delete, truncate')
               or has_any_column_privilege('erp_app', oid, 'select, insert, update')
            union all
            select 'erp_reader has access to table ' || name from relations
            where not is_view
              and (has_table_privilege('erp_reader', oid, 'select, insert, update, delete, truncate')
                   or has_any_column_privilege('erp_reader', oid, 'select, insert, update'))
            union all
            select 'erp_reader can change ' || name from relations
            where is_view
              and (has_table_privilege('erp_reader', oid, 'insert, update, delete, truncate')
                   or has_any_column_privilege('erp_reader', oid, 'insert, update'))
            union all
            select 'no security definer: ' || name from routines
            where not prosecdef
              and (prokind = 'p' or has_function_privilege('erp_app', oid, 'execute'))
            union all
            select 'no empty search_path: ' || name from routines
            where not coalesce(proconfig, '{}') @> array['search_path=""']
            union all
            select 'everyone can execute ' || name from routines
            where exists (select from aclexplode(coalesce(proacl, acldefault('f', proowner)))
                          where grantee = 0 and privilege_type = 'EXECUTE')
            """;

    private static final String GOOD_PROCEDURE =
            "create procedure app.good() language sql security definer set search_path = ''"
                    + " as 'select 1'";

    @Test
    void noObjectBreaksTheRules() {
        assertThat(ADMIN.sql(BROKEN_RULES).query(String.class).list()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '`',
            textBlock =
                    """
                    grant select on app.probe_stock to erp_app                | erp_app has access to app.probe_stock
                    grant select (product) on app.probe_stock to erp_app      | erp_app has access to app.probe_stock
                    grant select on app.probe_document_list to erp_app        | erp_app has access to app.probe_document_list
                    grant select on app.probe_stock to erp_reader             | erp_reader has access to table app.probe_stock
                    grant update on app.probe_document_list to erp_reader     | erp_reader can change app.probe_document_list
                    alter procedure app.good() security invoker               | no security definer: app.good()
                    alter procedure app.good() reset search_path              | no empty search_path: app.good()
                    alter procedure app.good() set search_path = app          | no empty search_path: app.good()
                    grant execute on procedure app.good() to public           | everyone can execute app.good()
                    """)
    void brokenRuleIsFound(String change, String problem) {
        assertThat(problemsAfter(GOOD_PROCEDURE, change)).containsExactly(problem);
    }

    @Test
    void newProcedureIsClosedUntilGranted() {
        assertThat(problemsAfter(GOOD_PROCEDURE)).isEmpty();
        var allowed =
                asOwner(db -> {
                    db.sql(GOOD_PROCEDURE).update();
                    return db.sql(
                                    "select has_function_privilege('erp_app',"
                                            + " 'app.good()', 'execute')")
                            .query(Boolean.class)
                            .single();
                });
        assertThat(allowed).isFalse();
    }

    @Test
    void usersAreLimited() {
        var powerful =
                ADMIN.sql(
                                """
                                select rolname from pg_roles
                                where rolname in ('erp_owner', 'erp_app', 'erp_reader')
                                  and not (rolsuper or rolcreaterole or rolcreatedb or rolbypassrls)
                                order by rolname
                                """)
                        .query(String.class)
                        .list();
        assertThat(powerful).containsExactly("erp_app", "erp_owner", "erp_reader");
        assertThat(ownerOfSchema("app")).isEqualTo("erp_owner");
        assertThat(ownerOfSchema("audit")).isEqualTo("erp_owner");
    }

    private static String ownerOfSchema(String schema) {
        return ADMIN.sql("select nspowner::regrole::text from pg_namespace where nspname = ?")
                .param(schema)
                .query(String.class)
                .single();
    }

    private static List<String> problemsAfter(String... changes) {
        return asOwner(db -> {
            for (var change : changes) {
                db.sql(change).update();
            }
            return db.sql(BROKEN_RULES).query(String.class).list();
        });
    }

    /** Everything done here is rolled back. */
    private static <T> T asOwner(java.util.function.Function<JdbcClient, T> work) {
        var dataSource = new DriverManagerDataSource(URL, "erp_owner", "test");
        return new TransactionTemplate(new JdbcTransactionManager(dataSource))
                .execute(status -> {
                    status.setRollbackOnly();
                    return work.apply(JdbcClient.create(dataSource));
                });
    }
}
