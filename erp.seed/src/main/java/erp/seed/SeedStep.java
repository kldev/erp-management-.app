package erp.seed;

import java.sql.SQLException;
import java.util.List;

/**
 * One kind of sample data. It adds only what is missing and never changes what is already there, so
 * the program can run again after somebody has worked on the data.
 */
interface SeedStep {

    String name();

    Summary run(Database database) throws SQLException;

    record Summary(List<String> added, List<String> existing) {}
}
