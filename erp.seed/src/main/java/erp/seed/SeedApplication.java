package erp.seed;

import java.io.PrintStream;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Supplier;

/** Adds sample data to a database that the API has already prepared. Safe to run again. */
public final class SeedApplication {

    private static final Path LOCAL_SETTINGS = Path.of("../infrastructure/.env");

    private SeedApplication() {}

    public static void main(String[] args) {
        System.exit(
                run(() -> Settings.load(LOCAL_SETTINGS, System.getenv()), System.out, System.err));
    }

    /** Returns the exit code. */
    static int run(Supplier<Settings> source, PrintStream out, PrintStream err) {
        try {
            var settings = source.get();
            try (var database = Database.open(settings)) {
                for (var step : steps(settings)) {
                    print(step.name(), step.run(database), out);
                }
            }
            return 0;
        } catch (SeedException e) {
            err.println(e.getMessage());
        } catch (SQLException e) {
            err.println("The database refused: " + e.getMessage());
        }
        return 1;
    }

    /** In the order of dependencies: each step may use the data of the earlier ones. */
    private static List<SeedStep> steps(Settings settings) {
        return List.of(
                new AccountsSeed(settings.password()),
                new CatalogSeed(),
                new StockSeed(),
                new CustomersSeed(),
                new OrdersSeed(),
                new InvoicesSeed(),
                new SuppliersSeed(),
                new PurchasesSeed());
    }

    private static void print(String name, SeedStep.Summary summary, PrintStream out) {
        out.printf(
                "%s: %d added, %d already there%n",
                name, summary.added().size(), summary.existing().size());
        summary.added().forEach(item -> out.println("  + " + item));
        summary.skipped().forEach(item -> out.println("  - skipped: " + item));
    }
}
