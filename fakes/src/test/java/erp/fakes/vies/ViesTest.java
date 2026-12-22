package erp.fakes.vies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.fakes.FakesSupport;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;

/** The expected answers have the shape of the real ones from 22 December 2026. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"fakes.slow-answer=300ms", "fakes.no-answer=3s"})
class ViesTest extends FakesSupport {

    @AfterEach
    void backToNormal() throws Exception {
        control("vies", "ok");
    }

    @ParameterizedTest
    @CsvSource({
        "DE, 000000071, true",
        "BE, 0000000196, false",
        "EL, 000000000, true",
        "NL, 000000006B01, true",
        "ES, X0000000T, true",
    })
    void theLastCharacterDecides(String country, String number, boolean valid) throws Exception {
        var response = check(country, number);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).startsWith("application/json"));
        assertThat(response.body())
                .matches(
                        """
                        \\{"countryCode":"%s","vatNumber":"%s",\
                        "requestDate":"\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d(\\.\\d{3})?Z",\
                        "valid":%s,"requestIdentifier":"","name":"---","address":"---"}\
                        """
                                .formatted(country, number, valid));
    }

    @ParameterizedTest
    @CsvSource({
        // The code of Greece in VIES is EL.
        "'{\"countryCode\":\"GR\",\"vatNumber\":\"000000000\"}', 200, INVALID_INPUT",
        "'{\"countryCode\":\"CH\",\"vatNumber\":\"123\"}', 200, INVALID_INPUT",
        "'{\"countryCode\":\"DE\",\"vatNumber\":\"\"}', 400, VOW-ERR-11",
        "'{\"countryCode\":\"DE\"}', 500, VOW-ERR-1",
    })
    void refusesLikeVies(String body, int status, String error) throws Exception {
        assertFailure(ask(body), status, error);
    }

    @Test
    void failsOnRequestAndWorksAgain() throws Exception {
        control("vies", "error");
        assertFailure(check("DE", "000000071"), 500, "VOW-ERR-1");
        control("vies", "unavailable");
        assertFailure(check("DE", "000000071"), 200, "MS_UNAVAILABLE");
        control("vies", "slow");
        var start = System.nanoTime();
        assertThat(check("DE", "000000071").body()).contains("\"valid\":true");
        assertThat(Duration.ofNanos(System.nanoTime() - start))
                .isGreaterThan(Duration.ofMillis(290));
        control("vies", "no_answer");
        assertThatThrownBy(() -> check("DE", "000000071")).isInstanceOf(HttpTimeoutException.class);
        control("vies", "ok");
        assertThat(check("DE", "000000071").body()).contains("\"valid\":true");
    }

    @Test
    void theBankAndViesFailSeparately() throws Exception {
        control("nbp", "error");
        assertThat(check("DE", "000000071").body()).contains("\"valid\":true");
        control("nbp", "ok");
    }

    @Test
    void anUnknownModeIsRefused() throws Exception {
        assertThat(put("/control/vies", "{\"mode\":\"no_data\"}").statusCode()).isEqualTo(400);
    }

    private static void assertFailure(HttpResponse<String> response, int status, String error) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body())
                .isEqualTo(
                        "{\"actionSucceed\":false,\"errorWrappers\":[{\"error\":\"%s\"}]}"
                                .formatted(error));
    }

    private HttpResponse<String> check(String country, String number) throws Exception {
        return ask("{\"countryCode\":\"%s\",\"vatNumber\":\"%s\"}".formatted(country, number));
    }

    private HttpResponse<String> ask(String body) throws Exception {
        return send(
                HttpRequest.newBuilder(uri("/vies/check-vat-number"))
                        .timeout(Duration.ofSeconds(1))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)));
    }
}
