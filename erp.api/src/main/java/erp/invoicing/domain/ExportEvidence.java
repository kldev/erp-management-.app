package erp.invoicing.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.time.LocalDate;
import java.util.UUID;

/** A document saying that the goods have left Poland. Only its data, without a file. */
public record ExportEvidence(
        UUID id, EvidenceKind kind, String documentNumber, LocalDate documentDate) {

    public static final int MAX_NUMBER = 100;

    /** An older date is a slip while typing, e.g. the year 26. */
    private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);

    /** As it came in a request. */
    public record Input(String kind, String documentNumber, LocalDate documentDate) {}

    /** The result is valid only when no check failed. */
    public static ExportEvidence check(Checks checks, UUID id, Input input, LocalDate today) {
        var kind = EvidenceKind.check(checks, "kind", input.kind()).orElse(null);
        var number = checks.text("documentNumber", input.documentNumber(), MAX_NUMBER);
        var date = input.documentDate();
        checks.required("documentDate", date);
        if (date != null && (date.isBefore(MIN_DATE) || date.isAfter(today))) {
            checks.add("documentDate", GeneralErrors.OUT_OF_RANGE);
        }
        return new ExportEvidence(id, kind, number, date);
    }

    boolean isSameDocument(ExportEvidence other) {
        return kind == other.kind && documentNumber.equals(other.documentNumber);
    }
}
