package erp.tax.adapter.vies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxNumber;
import erp.tax.application.VatNumberRegister.NoAnswerException;
import erp.testing.OutsideServer;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ViesClientTest {

    /** The real answer of 22 December 2026, only with another number. */
    private static final String ANSWER =
            """
            {"countryCode":"%s","vatNumber":"000000071","requestDate":"2026-12-22T13:12:08.470Z",\
            "valid":%s,"requestIdentifier":"","name":"---","address":"---","traderName":"---",\
            "traderNameMatch":"NOT_PROCESSED"}\
            """;

    private final OutsideServer vies = new OutsideServer();
    private final ViesClient client = new ViesClient(vies.url() + "/vies", Duration.ofMillis(500));

    @AfterEach
    void stop() {
        vies.close();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void readsTheResult(boolean valid) {
        vies.answer(200, ANSWER.formatted("DE", valid));

        assertThat(ask("DE")).isEqualTo(valid);
        assertThat(vies.requests()).containsExactly("/vies/check-vat-number");
        assertThat(vies.bodies())
                .containsExactly("{\"countryCode\":\"DE\",\"vatNumber\":\"000000071\"}");
    }

    @Test
    void greeceHasItsOwnPrefix() {
        vies.answer(200, ANSWER.formatted("EL", true));

        assertThat(ask("GR")).isTrue();
        assertThat(vies.bodies().getFirst()).contains("\"countryCode\":\"EL\"");
    }

    /** The most dangerous mistake would be to take a failure for a number that is not valid. */
    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"actionSucceed\":false,\"errorWrappers\":[{\"error\":\"MS_UNAVAILABLE\"}]}",
                "{\"actionSucceed\":false,\"errorWrappers\":[{\"error\":\"INVALID_INPUT\"}]}",
                "",
                "null",
                "{}",
                "<html></html>",
                "{\"countryCode\":\"DE\"}",
                "{\"countryCode\":\"DE\",\"valid\":null}",
                "{\"countryCode\":\"DE\",\"valid\":\"\"}",
                "{\"countryCode\":\"BE\",\"valid\":true}",
                "{\"valid\":true}",
            })
    void anAnswerWithoutAResultIsNotAResult(String body) {
        vies.answer(200, body);

        assertThatThrownBy(() -> ask("DE")).isInstanceOf(NoAnswerException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {302, 400, 404, 429, 500, 503})
    void anotherStatusIsNotAResult(int status) {
        vies.answer(status, ANSWER.formatted("DE", false));

        assertThatThrownBy(() -> ask("DE")).isInstanceOf(NoAnswerException.class);
    }

    @Test
    void doesNotWaitForever() {
        vies.answerAfter(Duration.ofSeconds(5), ANSWER.formatted("DE", true));
        var start = System.nanoTime();

        assertThatThrownBy(() -> ask("DE")).isInstanceOf(NoAnswerException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(3));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ec.europa.eu", "ftp://ec.europa.eu", "https://"})
    void aWrongAddressStopsTheApplication(String url) {
        assertThatThrownBy(() -> new ViesClient(url)).isInstanceOf(RuntimeException.class);
    }

    private boolean ask(String country) {
        return client.isValid(new TaxNumber(new CountryCode(country), "000000071"));
    }
}
