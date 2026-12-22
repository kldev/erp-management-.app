package erp.invoicing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import erp.shared.domain.FieldError;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InvoiceDraftTest {

    private static final UUID CUSTOMER = new UUID(0, 1);
    private static final LocalDate DUE = LocalDate.of(2026, 10, 23);
    private static final InvoiceItem.Input LINE = line("Montaż", "standard", 3, "150.00");

    private final Checks checks = new Checks();

    @Test
    void anItemHasNoSkuAndNoDiscount() {
        var draft =
                InvoiceDraft.check(
                        checks,
                        new InvoiceDraft.Input(
                                CUSTOMER,
                                "PLN",
                                DUE,
                                List.of(line("  Montaż mebli ", "reduced", 3, "150.5"))));

        assertThat(checks.failed()).isFalse();
        assertThat(draft)
                .isEqualTo(
                        new InvoiceDraft(
                                CUSTOMER,
                                DUE,
                                List.of(
                                        new InvoiceItem(
                                                null,
                                                "Montaż mebli",
                                                VatCategory.REDUCED,
                                                3,
                                                pln("150.50"),
                                                BigDecimal.ZERO,
                                                pln("451.50")))));
    }

    @Test
    void allErrorsComeAtOnceWithTheirLines() {
        InvoiceDraft.check(
                checks,
                new InvoiceDraft.Input(
                        null,
                        null,
                        null,
                        Collections.unmodifiableList(
                                Arrays.asList(
                                        LINE,
                                        null,
                                        line("x".repeat(201), "luxury", 0, "1.001"),
                                        line("Montaż", "zero", 1_000_001, "10000000")))));

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("customerId", "general.required"),
                        new FieldError("currency", "general.required"),
                        new FieldError("dueDate", "general.required"),
                        new FieldError("lines[1].name", "general.required"),
                        new FieldError("lines[1].vatCategory", "general.required"),
                        new FieldError("lines[1].quantity", "general.required"),
                        new FieldError("lines[1].unitPrice", "general.required"),
                        new FieldError("lines[2].name", "general.too_long"),
                        new FieldError("lines[2].vatCategory", "tax.unknown_category"),
                        new FieldError("lines[2].quantity", "general.out_of_range"),
                        new FieldError("lines[2].unitPrice", "general.out_of_range"),
                        new FieldError("lines[3].quantity", "general.out_of_range"),
                        new FieldError("lines[3].unitPrice", "general.out_of_range"));
    }

    @Test
    void thereAreFromOneToAHundredLines() {
        InvoiceItem.check(checks, Currency.PLN, Collections.nCopies(100, LINE));
        assertThat(checks.failed()).isFalse();

        InvoiceItem.check(checks, Currency.PLN, null);
        InvoiceItem.check(checks, Currency.PLN, List.of());
        InvoiceItem.check(checks, Currency.PLN, Collections.nCopies(101, LINE));
        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("lines", "invoice.no_lines"),
                        new FieldError("lines", "invoice.no_lines"),
                        new FieldError("lines", "general.out_of_range"));
    }

    @ParameterizedTest
    @CsvSource({
        "1999-12-31, false",
        "2000-01-01, true",
        "2099-12-31, true",
        "2100-01-01, false",
        "0026-10-23, false",
    })
    void aSlipInTheYearIsFound(LocalDate date, boolean valid) {
        DueDate.check(checks, "dueDate", date);

        assertThat(checks.errors())
                .isEqualTo(
                        valid
                                ? List.of()
                                : List.of(new FieldError("dueDate", "general.out_of_range")));
    }

    private static InvoiceItem.Input line(
            String name, String category, Integer quantity, String price) {
        return new InvoiceItem.Input(name, category, quantity, new Money.Input(price, "PLN"));
    }

    private static Money pln(String amount) {
        return new Money(new BigDecimal(amount), Currency.PLN);
    }
}
