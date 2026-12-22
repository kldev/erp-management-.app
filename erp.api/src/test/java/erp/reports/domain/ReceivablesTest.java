package erp.reports.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.reports.domain.Receivables.Due;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReceivablesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    private static final UUID LINGUA = new UUID(0, 1);
    private static final UUID HOTEL = new UUID(0, 2);
    private static final UUID OFFICE = new UUID(0, 3);

    @ParameterizedTest
    @CsvSource({
        "-14, NOT_YET",
        "0, NOT_YET",
        "1, UP_TO_30_DAYS",
        "30, UP_TO_30_DAYS",
        "31, UP_TO_60_DAYS",
        "60, UP_TO_60_DAYS",
        "61, UP_TO_90_DAYS",
        "90, UP_TO_90_DAYS",
        "91, LONGER",
        "1000, LONGER"
    })
    void countsDaysAfterTheDueDate(int days, Overdue expected) {
        assertThat(Overdue.on(TODAY, TODAY.minusDays(days))).isEqualTo(expected);
    }

    @Test
    void sumsEachCustomerAndAllOfThem() {
        var receivables =
                Receivables.of(
                        TODAY,
                        List.of(
                                due(LINGUA, 5, "10.10"),
                                due(LINGUA, 20, "0.20"),
                                due(LINGUA, 100, "3.00"),
                                due(HOTEL, 31, "7.00")));

        assertThat(receivables.day()).isEqualTo(TODAY);
        assertThat(receivables.total().total()).isEqualTo(pln("20.30"));
        assertThat(receivables.total().in(Overdue.UP_TO_60_DAYS)).isEqualTo(pln("7.00"));
        var lingua = receivables.customers().getFirst().amounts();
        assertThat(lingua.total()).isEqualTo(pln("13.30"));
        assertThat(lingua.in(Overdue.UP_TO_30_DAYS)).isEqualTo(pln("10.30"));
        assertThat(lingua.in(Overdue.LONGER)).isEqualTo(pln("3.00"));
        assertThat(lingua.in(Overdue.NOT_YET)).isEqualTo(pln("0.00"));
    }

    @Test
    void startsWithTheOneWhoIsLateWithTheMost() {
        var receivables =
                Receivables.of(
                        TODAY,
                        List.of(
                                due(OFFICE, -5, "900.00"),
                                due(LINGUA, 1, "50.00"),
                                due(HOTEL, 1, "50.00"),
                                due(HOTEL, 0, "1.00")));

        assertThat(receivables.customers())
                .extracting(Receivables.Customer::id)
                .containsExactly(HOTEL, LINGUA, OFFICE);
    }

    @Test
    void equalCustomersStayInTheOrderInWhichTheyCame() {
        var receivables =
                Receivables.of(
                        TODAY,
                        List.of(
                                due(OFFICE, 1, "5.00"),
                                due(LINGUA, 1, "5.00"),
                                due(HOTEL, 1, "5.00")));

        assertThat(receivables.customers())
                .extracting(Receivables.Customer::id)
                .containsExactly(OFFICE, LINGUA, HOTEL);
    }

    @Test
    void nobodyHasToPay() {
        var receivables = Receivables.of(TODAY, List.of());

        assertThat(receivables.customers()).isEmpty();
        assertThat(receivables.total().total()).isEqualTo(pln("0.00"));
    }

    private static Due due(UUID customer, int daysAgo, String amount) {
        return new Due(customer, "Customer", TODAY.minusDays(daysAgo), pln(amount));
    }

    private static Money pln(String amount) {
        return new Money(new BigDecimal(amount), Currency.PLN);
    }
}
