package erp;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WriteSqlTest {

    @Test
    void javaDoesNotChangeData() throws IOException {
        var sources = read(Path.of("src/main/java"), ".java");
        sources.putAll(read(Path.of("src/test/java/erp/probe"), ".java"));

        assertThat(sources).isNotEmpty();
        assertThat(sources)
                .allSatisfy((_, source) -> assertThat(SqlRules.writesInJava(source)).isEmpty());
    }

    @Test
    void proceduresChangeOnlyTablesOfTheirModule() throws IOException {
        var migrations = read(Path.of("src/main/resources/db/migration"), ".sql");
        migrations.putAll(read(Path.of("src/test/resources/db"), ".sql"));

        assertThat(migrations).isNotEmpty();
        assertThat(SqlRules.foreignWrites(migrations)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "db.sql(\"insert into app.x values (1)\")",
                "db.sql(\"UPDATE app.x SET a = 1\")",
                "db.sql(\"update app.x\" + \" set a = 1\")",
                "db.sql(\"update app.x t set a = 1\")",
                "db.sql(\"delete from app.x\")",
                "db.sql(\"truncate app.x\")",
                "db.sql(\"\"\"\n  merge\n  into app.x\"\"\")",
            })
    void writeInJavaIsFound(String source) {
        assertThat(SqlRules.writesInJava(source)).hasSize(1);
    }

    @Test
    void readsCallsAndCommentsAreAllowed() {
        assertThat(
                        SqlRules.writesInJava(
                                """
                                // insert into app.x
                                /* delete from app.x */
                                db.sql("call app.order_update(?)");
                                db.sql("select a from app.x for update");
                                """))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "insert into app.stock values (1);",
                "update app.stock set a = 1;",
                "update only app.stock s set a = 1;",
                "delete from app.stock;",
                "merge into app.stock using app.orders on true when matched then delete;",
                "truncate table app.stock;",
                "update stock set a = 1;",
                "execute statement;",
            })
    void foreignWriteIsFound(String statement) {
        var migrations =
                Map.of(
                        "stock/V1.sql", "create table app.stock (a int);",
                        "orders/V1.sql", "create table app.orders (a int);",
                        "orders/R__1.sql", statement);

        assertThat(SqlRules.foreignWrites(migrations))
                .singleElement()
                .asString()
                .startsWith("orders/R__1.sql");
    }

    @Test
    void ownWritesLocksAndGrantsAreAllowed() {
        var migrations =
                Map.of(
                        "stock/V1.sql",
                        "create table app.stock (a int);",
                        "stock/R__1.sql",
                        """
                        -- delete from app.orders
                        select from app.stock for update;
                        insert into app.stock values (1) on conflict do update set a = 2;
                        create trigger t before update on app.stock
                            for each row execute function app.f();
                        grant execute on procedure app.p to erp_app;
                        """);

        assertThat(SqlRules.foreignWrites(migrations)).isEmpty();
    }

    /** The key is the path below the root, e.g. "core/V002_01__schemas.sql". */
    private static Map<String, String> read(Path root, String extension) throws IOException {
        var files = new HashMap<String, String>();
        try (var paths = Files.walk(root)) {
            for (var path : paths.filter(p -> p.toString().endsWith(extension)).toList()) {
                files.put(
                        root.relativize(path).toString().replace('\\', '/'),
                        Files.readString(path));
            }
        }
        return files;
    }
}
