package erp.tax.adapter.nbp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.tax.application.NationalBank.NoRatesException;
import erp.testing.OutsideServer;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NbpClientTest {

    /** The real answer of 22 December 2026. */
    private static final String RATES =
            """
            {"table":"A","currency":"euro","code":"EUR","rates":[\
            {"no":"246/A/NBP/2026","effectiveDate":"2026-12-18","mid":4.4470},\
            {"no":"247/A/NBP/2026","effectiveDate":"2026-12-21","mid":4.4290}]}\
            """;

    private final OutsideServer bank = new OutsideServer();
    private final NbpClient client = new NbpClient(bank.url() + "/nbp", Duration.ofMillis(500));

    @AfterEach
    void stop() {
        bank.close();
    }

    @Test
    void readsPublishedRates() {
        bank.answer(200, RATES);

        assertThat(ask())
                .isEqualTo(
                        List.of(
                                rate("4.4470", "246/A/NBP/2026", LocalDate.of(2026, 12, 18)),
                                rate("4.4290", "247/A/NBP/2026", LocalDate.of(2026, 12, 21))));
        assertThat(bank.requests())
                .containsExactly(
                        "/nbp/api/exchangerates/rates/a/eur/2026-12-12/2026-12-21/?format=json");
    }

    @ParameterizedTest
    @ValueSource(ints = {302, 400, 404, 500, 503})
    void anotherStatusIsNoRate(int status) {
        bank.answer(status, "404 NotFound - Not Found - Brak danych");

        assertThatThrownBy(this::ask).isInstanceOf(NoRatesException.class);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "null",
                "{}",
                "<html></html>",
                "{\"code\":\"EUR\"}",
                "{\"code\":\"USD\",\"rates\":[]}",
                "{\"code\":\"EUR\",\"rates\":[null]}",
                "{\"code\":\"EUR\",\"rates\":[{\"no\":\"1\",\"effectiveDate\":\"2026-12-21\"}]}",
                "{\"code\":\"EUR\",\"rates\":[{\"no\":\"1\",\"mid\":4.3}]}",
                "{\"code\":\"EUR\",\"rates\":[{\"effectiveDate\":\"2026-12-21\",\"mid\":4.3}]}",
                "{\"code\":\"EUR\",\"rates\":[{\"no\":\"1\",\"effectiveDate\":\"2026-12-21\",\"mid\":0}]}",
                "{\"code\":\"EUR\",\"rates\":[{\"no\":\"1\",\"effectiveDate\":\"2026-12-21\",\"mid\":4.30001}]}",
                "{\"code\":\"EUR\",\"rates\":[{\"no\":\"1\",\"effectiveDate\":\"21.12.2026\",\"mid\":4.3}]}",
            })
    void aWrongAnswerIsNoRate(String body) {
        bank.answer(200, body);

        assertThatThrownBy(this::ask).isInstanceOf(NoRatesException.class);
    }

    @Test
    void doesNotWaitForever() {
        bank.answerAfter(Duration.ofSeconds(5), RATES);
        var start = System.nanoTime();

        assertThatThrownBy(this::ask).isInstanceOf(NoRatesException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    void nobodyListening() {
        bank.close();

        assertThatThrownBy(this::ask).isInstanceOf(NoRatesException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "api.nbp.pl", "ftp://api.nbp.pl", "https://"})
    void aWrongAddressStopsTheApplication(String url) {
        assertThatThrownBy(() -> new NbpClient(url)).isInstanceOf(RuntimeException.class);
    }

    private List<ExchangeRate> ask() {
        return client.published(
                Currency.EUR, LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 21));
    }

    private static ExchangeRate rate(String rate, String table, LocalDate day) {
        return new ExchangeRate(Currency.EUR, new BigDecimal(rate), table, day);
    }
}
