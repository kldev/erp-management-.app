package erp.tax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import erp.shared.application.Actor;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.tax.application.KeepExchangeRates;
import erp.tax.application.SavedExchangeRates;
import erp.testing.Concurrently;
import erp.testing.DatabaseSupport;
import erp.testing.OutsideServer;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Collections;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Its own application, with the check running all the time. It must not outlive this class. */
@DirtiesContext
class ExchangeRatesIT extends DatabaseSupport {

    private static final OutsideServer BANK = new OutsideServer();

    @Autowired ExchangeRates rates;
    @Autowired SavedExchangeRates saved;
    @Autowired KeepExchangeRates keepExchangeRates;
    @Autowired WriteSession writeSession;
    @Autowired Today today;

    @DynamicPropertySource
    static void bank(DynamicPropertyRegistry registry) {
        registry.add("erp.nbp-url", BANK::url);
        registry.add("erp.exchange-rates.first-check-after", () -> "0s");
        registry.add("erp.exchange-rates.check-every", () -> "100ms");
    }

    @AfterAll
    static void stopBank() {
        BANK.close();
    }

    /** A check started before may still save the rate of the previous test. */
    @BeforeEach
    void withoutRate() {
        BANK.answer(500, "");
        await().during(Duration.ofMillis(300))
                .atMost(Duration.ofSeconds(5))
                .until(() -> {
                    var empty = count() == 0;
                    ADMIN.sql("truncate app.exchange_rates").update();
                    return empty;
                });
    }

    @Test
    void worksWithoutTheBankAndFetchesTheRateWhenItIsBack() throws Exception {
        assertThat(rates.forDocumentsOf(today.date(), Currency.EUR)).isEmpty();
        assertThat(get("/actuator/health/readiness").statusCode()).isEqualTo(200);

        BANK.answer(200, table("4.3000", today.date().minusDays(1)));

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() ->
                        assertThat(rates.forDocumentsOf(today.date(), Currency.EUR))
                                .contains(rate("4.3000", today.date().minusDays(1))));
        // A rate of today says nothing about other days.
        assertThat(rates.forDocumentsOf(today.date().plusDays(1), Currency.EUR)).isEmpty();
        assertThat(rates.forDocumentsOf(today.date().minusDays(1), Currency.EUR)).isEmpty();
    }

    @Test
    void theBankIsNotAskedAgainOnTheSameDay() throws Exception {
        BANK.answer(200, table("4.3000", today.date().minusDays(1)));
        await().atMost(Duration.ofSeconds(5)).until(() -> count() == 1);
        Thread.sleep(200);
        var asked = BANK.requests().size();

        assertThat(keepExchangeRates.handle()).isEmpty();
        Thread.sleep(300);

        assertThat(BANK.requests()).hasSize(asked);
    }

    @Test
    void aTableOfTodayIsNotSaved() throws Exception {
        BANK.answer(200, table("4.3000", today.date()));

        Thread.sleep(300);

        assertThat(count()).isZero();
    }

    @Test
    void manyInstancesAtOnceSaveOneRate() throws Exception {
        BANK.answerAfter(Duration.ofMillis(200), table("4.3000", today.date().minusDays(1)));
        Callable<Boolean> check =
                () -> {
                    keepExchangeRates.handle();
                    return true;
                };

        assertThat(Concurrently.run(Collections.nCopies(8, check))).hasSize(8);

        assertThat(count()).isEqualTo(1);
    }

    @Test
    void aSavedRateNeverChanges() {
        var day = LocalDate.of(2026, 12, 22);
        var first = rate("4.4290", LocalDate.of(2026, 12, 21));

        save(day, first);
        save(day, rate("4.9999", LocalDate.of(2026, 12, 18)));

        assertThat(rates.forDocumentsOf(day, Currency.EUR)).contains(first);
    }

    @ParameterizedTest
    @CsvSource({
        "EUR, 2026-12-22, 4.3, 1, 2026-12-22",
        "EUR, 2026-12-22, 0, 1, 2026-12-21",
        "EUR, 2026-12-22, 4.3, '', 2026-12-21",
        "PLN, 2026-12-22, 1, 1, 2026-12-21"
    })
    void theTableRefusesAWrongRate(
            String currency, LocalDate day, BigDecimal rate, String table, LocalDate published) {
        var insert =
                ADMIN.sql(
                                "insert into app.exchange_rates"
                                        + " (currency, document_day, rate, table_number, published_on)"
                                        + " values (?, ?, ?, ?, ?)")
                        .params(currency, day, rate, table, published);

        assertThatThrownBy(insert::update).isInstanceOf(DataIntegrityViolationException.class);
    }

    private void save(LocalDate day, ExchangeRate rate) {
        Actor.<Boolean, RuntimeException>callAs(
                Actor.SYSTEM,
                () ->
                        writeSession.execute(() -> {
                            saved.save(day, rate);
                            return true;
                        }));
    }

    private static int count() {
        return ADMIN.sql("select count(*) from app.exchange_rates").query(Integer.class).single();
    }

    private static ExchangeRate rate(String rate, LocalDate published) {
        return new ExchangeRate(Currency.EUR, new BigDecimal(rate), "1/A/NBP/2026", published);
    }

    private static String table(String rate, LocalDate published) {
        return """
        {"table":"A","code":"EUR","rates":[{"no":"1/A/NBP/2026","effectiveDate":"%s","mid":%s}]}
        """
                .formatted(published, rate);
    }
}
