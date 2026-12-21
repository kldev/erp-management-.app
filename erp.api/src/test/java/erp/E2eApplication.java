package erp;

import java.util.HashMap;
import org.springframework.boot.SpringApplication;

/**
 * The real application on an empty database in a container, for the tests of the screens. The
 * database disappears together with this program.
 */
public final class E2eApplication {

    private E2eApplication() {}

    public static void main(String[] args) {
        var settings = new HashMap<>(DatabaseSupport.settings());
        // Set by the test runner, which also signs in as this administrator.
        for (var name :
                new String[] {
                    "API_PORT", "ERP_PUBLIC_ORIGIN", "ERP_ADMIN_EMAIL", "ERP_ADMIN_PASSWORD"
                }) {
            settings.put(name, System.getenv(name));
        }
        var arguments =
                settings.entrySet().stream()
                        .map(entry -> "--" + entry.getKey() + "=" + entry.getValue())
                        .toArray(String[]::new);
        SpringApplication.run(ErpApplication.class, arguments);
    }
}
