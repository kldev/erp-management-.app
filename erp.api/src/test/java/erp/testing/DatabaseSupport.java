package erp.testing;

import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Base of all tests that need a database. They share one container and one running application,
 * whose users come from the same script as in local development.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // Tests say themselves whether there is an exchange rate or a result of VIES.
        properties = {
            "erp.exchange-rates.first-check-after=1d",
            "erp.vat-numbers.first-check-after=1d"
        })
public abstract class DatabaseSupport {

    public static final UUID EWA = new UUID(0, 1);

    private static final String PASSWORD = "test";
    private static final PostgreSQLContainer POSTGRES = start();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    public static final String URL =
            "jdbc:postgresql://%s:%d/erp"
                    .formatted(POSTGRES.getHost(), POSTGRES.getMappedPort(5432));

    /** The superuser prepares data and checks results behind the application's back. */
    public static final JdbcClient ADMIN =
            JdbcClient.create(
                    new DriverManagerDataSource(
                            // Audit triggers need an actor also when a test prepares data.
                            URL + "?options=-c%20erp.actor_id=" + EWA, "postgres", PASSWORD));

    @Autowired protected HikariDataSource readPool;

    @Autowired
    @Qualifier("writeDataSource")
    protected HikariDataSource writePool;

    @Value("${local.server.port}")
    protected int port;

    public static Map<String, String> settings() {
        return Map.ofEntries(
                Map.entry("DB_HOST", POSTGRES.getHost()),
                Map.entry("DB_PORT", POSTGRES.getMappedPort(5432).toString()),
                Map.entry("DB_NAME", "erp"),
                Map.entry("DB_OWNER_PASSWORD", PASSWORD),
                Map.entry("DB_APP_PASSWORD", PASSWORD),
                Map.entry("DB_READER_PASSWORD", PASSWORD),
                // Never the values from a local .env file.
                Map.entry("ERP_ADMIN_EMAIL", ""),
                Map.entry("ERP_ADMIN_PASSWORD", ""),
                Map.entry("ERP_PUBLIC_ORIGIN", "http://localhost:3000"),
                Map.entry("ERP_PASSWORD_MIN_LENGTH", "6"),
                // Nobody listens there, so no test asks the real services.
                Map.entry("ERP_NBP_URL", "http://127.0.0.1:1"),
                Map.entry("ERP_VIES_URL", "http://127.0.0.1:1"),
                Map.entry("erp.password-strength", "4"),
                Map.entry("springdoc.api-docs.enabled", "true"),
                Map.entry("spring.flyway.locations", "classpath:db/migration,classpath:db/probe"));
    }

    @DynamicPropertySource
    public static void database(DynamicPropertyRegistry registry) {
        settings().forEach((name, value) -> registry.add(name, () -> value));
    }

    @BeforeEach
    protected void clean() {
        ADMIN.sql("truncate app.probe_document, app.probe_stock").update();
        // Before the accounts, which are their authors.
        ADMIN.sql(
                        "truncate app.export_evidence, app.invoice_lines, app.invoices, app.order_lines, app.orders,"
                                + " app.purchase_order_lines, app.purchase_orders,"
                                + " app.document_numbers, app.customers, app.suppliers,"
                                + " app.stock_movements, app.low_stock_products, app.stock_items, app.products,"
                                + " app.categories")
                .update();
        ADMIN.sql("truncate app.exchange_rates, app.vat_number_checks").update();
        ADMIN.sql("truncate app.account_roles, app.sessions").update();
        // The system account comes from a migration, so every database has it.
        ADMIN.sql("delete from app.accounts where kind = 'person'").update();
        ADMIN.sql("truncate audit.change_log").update();
    }

    public static UUID addDocument(String number, String status) {
        var id = UUID.randomUUID();
        ADMIN.sql("insert into app.probe_document (id, number, status) values (?, ?, ?)")
                .params(id, number, status)
                .update();
        return id;
    }

    public static void addStock(String product, int quantity) {
        ADMIN.sql("insert into app.probe_stock values (?, ?)").params(product, quantity).update();
    }

    public static int stockOf(String product) {
        return ADMIN.sql("select quantity from app.probe_stock where product = ?")
                .param(product)
                .query(Integer.class)
                .single();
    }

    public static String numberOf(UUID document) {
        return ADMIN.sql("select number from app.probe_document where id = ?")
                .param(document)
                .query(String.class)
                .single();
    }

    protected HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return send(request(path).GET());
    }

    protected HttpResponse<String> post(String path, String body)
            throws IOException, InterruptedException {
        return send(
                request(path)
                        .header("Content-Type", "application/json")
                        .header("X-Actor", EWA.toString())
                        .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }

    private static HttpResponse<String> send(HttpRequest.Builder request)
            throws IOException, InterruptedException {
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static PostgreSQLContainer start() {
        var container =
                new PostgreSQLContainer("postgres:18.7")
                        .withUsername("postgres")
                        .withPassword(PASSWORD)
                        .withCopyFileToContainer(
                                MountableFile.forHostPath("../infrastructure/postgres/roles.sh"),
                                "/roles.sh");
        container.start();
        try {
            var result =
                    container.execInContainer(
                            "env",
                            "PGHOST=127.0.0.1",
                            "PGUSER=postgres",
                            "PGPASSWORD=" + PASSWORD,
                            "DB_NAME=erp",
                            "DB_OWNER_PASSWORD=" + PASSWORD,
                            "DB_APP_PASSWORD=" + PASSWORD,
                            "DB_READER_PASSWORD=" + PASSWORD,
                            "bash",
                            "/roles.sh");
            if (result.getExitCode() != 0) {
                throw new IllegalStateException(result.getStderr());
            }
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
        return container;
    }
}
