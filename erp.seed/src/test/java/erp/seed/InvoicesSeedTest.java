package erp.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The procedures save what they get, so wrong sample data would stay in the database. */
class InvoicesSeedTest {

    @Test
    void amountsAreCountedAsInTheApi() {
        for (var invoice : InvoicesSeed.INVOICES) {
            for (var line : invoice.lines()) {
                var paid = new BigDecimal(100).subtract(line.discount()).movePointLeft(2);
                assertThat(line.net())
                        .as("net of %s", line.name())
                        .isEqualTo(
                                line.unitPrice()
                                        .multiply(BigDecimal.valueOf(line.quantity()))
                                        .multiply(paid)
                                        .setScale(2, RoundingMode.HALF_UP));
                assertThat(line.vat())
                        .as("VAT of %s", line.name())
                        .isEqualTo(
                                line.net()
                                        .multiply(line.vatRate())
                                        .movePointLeft(2)
                                        .setScale(2, RoundingMode.HALF_UP));
            }
        }
    }

    @Test
    void invoicesFollowTheRulesOfTheApi() {
        assertThat(InvoicesSeed.INVOICES)
                .allSatisfy(invoice -> {
                    assertThat(invoice.customer().active()).isTrue();
                    if (invoice.order() != null) {
                        assertThat(invoice.order().status())
                                .isNotEqualTo(OrdersSeed.Status.CANCELLED);
                    }
                    if (invoice.isWithoutVat()) {
                        assertThat(invoice.deliveryCountry()).isNotEqualTo("PL");
                        assertThat(invoice.customer().taxNumber()).doesNotEndWith("6");
                    }
                });
        var active =
                InvoicesSeed.INVOICES.stream()
                        .filter(invoice -> invoice.order() != null)
                        .filter(invoice -> invoice.status() != InvoicesSeed.Status.CANCELLED)
                        .collect(Collectors.groupingBy(invoice -> invoice.order().id()));
        assertThat(active.values()).allMatch(invoices -> invoices.size() == 1);
    }

    /**
     * Months have different lengths, and in the first ones of a year the earlier are in the last
     * year.
     */
    @ParameterizedTest
    @ValueSource(strings = {"2027-01-01", "2027-03-31", "2028-02-29", "2026-12-22", "2026-07-31"})
    void invoicesComeFromEachOfTheFiveMonthsBefore(LocalDate today) {
        var months =
                InvoicesSeed.INVOICES.stream()
                        .map(invoice -> YearMonth.from(invoice.issuedOn(today)))
                        .collect(Collectors.toSet());

        assertThat(months)
                .contains(
                        IntStream.rangeClosed(0, 5)
                                .mapToObj(YearMonth.from(today)::minusMonths)
                                .toArray(YearMonth[]::new));
        assertThat(InvoicesSeed.INVOICES)
                .allMatch(invoice -> !invoice.issuedOn(today).isAfter(today));
    }
}
