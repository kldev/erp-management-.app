package erp.shared.application;

import java.util.function.Supplier;

/** The only way to change data. */
public interface WriteSession {

    /**
     * Runs the work in one write transaction on behalf of the current actor. Everything is saved
     * together or not at all. Views must not be read inside.
     *
     * @throws RefusedException when the database refuses, e.g. because the version is stale
     */
    <T> T execute(Supplier<T> work);
}
