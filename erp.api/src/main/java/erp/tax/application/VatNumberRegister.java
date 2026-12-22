package erp.tax.application;

import erp.shared.domain.TaxNumber;

public interface VatNumberRegister {

    /**
     * No answer, a refusal or an answer that makes no sense. It says nothing about the number, so
     * it must never be taken for a negative result.
     */
    class NoAnswerException extends RuntimeException {

        public NoAnswerException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * Waits for a service of the European Commission, so it must not be called in a transaction.
     */
    boolean isValid(TaxNumber number);
}
