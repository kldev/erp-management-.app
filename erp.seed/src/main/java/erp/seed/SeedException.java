package erp.seed;

/**
 * Something the person who runs the program can correct. The message is enough, without a stack
 * trace.
 */
class SeedException extends RuntimeException {

    SeedException(String message) {
        super(message);
    }

    SeedException(String message, Throwable cause) {
        super(message, cause);
    }
}
