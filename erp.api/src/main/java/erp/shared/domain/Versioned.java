package erp.shared.domain;

/** An object saved as a whole. Its version tells whether somebody changed it after it was read. */
public interface Versioned {

    long version();
}
