package erp.invoicing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Checks;
import erp.shared.domain.FieldError;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ExportEvidenceTest {

    private static final UUID ID = new UUID(0, 1);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

    private final Checks checks = new Checks();

    @Test
    void theNumberLosesItsSpaces() {
        assertThat(check("cmr", " CMR 12/2026 ", TODAY))
                .isEqualTo(new ExportEvidence(ID, EvidenceKind.CMR, "CMR 12/2026", TODAY));
        assertThat(checks.failed()).isFalse();
    }

    @Test
    void allErrorsComeAtOnce() {
        check(null, " ", null);
        check("letter", "x".repeat(101), TODAY);

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("kind", "general.required"),
                        new FieldError("documentNumber", "general.required"),
                        new FieldError("documentDate", "general.required"),
                        new FieldError("kind", "general.invalid_format"),
                        new FieldError("documentNumber", "general.too_long"));
    }

    @ParameterizedTest
    @CsvSource({
        "2026-12-22, false",
        "2026-12-23, true",
        "2000-01-01, false",
        "1999-12-31, true",
    })
    void theDateIsNotLaterThanToday(LocalDate date, boolean refused) {
        check("other", "1", date);

        assertThat(checks.failed()).isEqualTo(refused);
    }

    private ExportEvidence check(String kind, String number, LocalDate date) {
        return ExportEvidence.check(
                checks, ID, new ExportEvidence.Input(kind, number, date), TODAY);
    }
}
