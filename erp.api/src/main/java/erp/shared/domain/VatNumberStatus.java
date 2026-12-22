package erp.shared.domain;

/** What is known today about the EU VAT number of a buyer. */
public enum VatNumberStatus {
    VALID,
    INVALID,
    /** Also when the question was asked, but nobody has answered. */
    NOT_CHECKED
}
