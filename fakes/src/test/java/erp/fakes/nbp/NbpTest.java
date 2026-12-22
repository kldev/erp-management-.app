package erp.fakes.nbp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** The expected answers have the shape of the real ones from 22 December 2026. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"fakes.slow-answer=300ms", "fakes.no-answer=3s"})
class NbpTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String WEEK = "eur/2026-12-12/2026-12-21/?format=json";

    @TestConfiguration
    static class Tuesday {
        @Bean
        @Primary
        Clock tuesday() {
            return Clock.fixed(Instant.parse("2026-12-22T09:00:00Z"), ZoneId.of("Europe/Warsaw"));
        }
    }

    @Value("${local.server.port}")
    private int port;

    @AfterEach
    void backToNormal() throws Exception {
        control("ok");
    }

    @Test
    void givesTablesOfWorkingDaysInTheFormatOfTheBank() throws Exception {
        var response = rates("eur/2026-12-18/2026-12-21/?format=json");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).startsWith("application/json"));
        assertThat(response.body())
                .matches(
                        """
                        \\{"table":"A","currency":"euro","code":"EUR","rates":\\[\
                        \\{"no":"252/A/NBP/2026","effectiveDate":"2026-12-18","mid":4\\.[234]\\d{3}},\
                        \\{"no":"253/A/NBP/2026","effectiveDate":"2026-12-21","mid":4\\.[234]\\d{3}}]}\
                        """);
        assertThat(rates("EUR/2026-12-18/2026-12-21").body()).isEqualTo(response.body());
    }

    @ParameterizedTest
    @CsvSource({
        "eur/2026-12-19/2026-12-20/, 404, Brak danych",
        "usd/2026-12-18/2026-12-21/, 404, Brak danych",
        "eur/2026-13-40/2026-12-21/, 404, NotFound",
        "eur/2026-12-21/2026-12-18/, 400, Invalid date range",
        "eur/2026-12-21/2026-12-23/, 400, Invalid date range",
        "eur/2025-12-18/2026-12-21/, 400, Limit of 367 days",
    })
    void refusesLikeTheBank(String path, int status, String text) throws Exception {
        var response = rates(path);

        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).contains(text);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).startsWith("text/plain"));
    }

    @Test
    void ratesStayBetweenTheLimitsAndChange() {
        var rates = PublishedRate.between(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        assertThat(rates).hasSize(261);
        assertThat(rates)
                .allSatisfy(rate -> {
                    assertThat(rate.mid()).isBetween(new BigDecimal("4.2"), new BigDecimal("4.4"));
                    assertThat(rate.mid().scale()).isEqualTo(4);
                });
        assertThat(rates.stream().map(PublishedRate::mid).distinct()).hasSizeGreaterThan(200);
    }

    @Test
    void failsOnRequestAndWorksAgain() throws Exception {
        control("error");
        assertThat(rates(WEEK).statusCode()).isEqualTo(500);
        control("no_data");
        assertThat(rates(WEEK).statusCode()).isEqualTo(404);
        control("slow");
        var start = System.nanoTime();
        assertThat(rates(WEEK).statusCode()).isEqualTo(200);
        assertThat(Duration.ofNanos(System.nanoTime() - start))
                .isGreaterThan(Duration.ofMillis(290));
        control("no_answer");
        assertThatThrownBy(() -> rates(WEEK)).isInstanceOf(HttpTimeoutException.class);
        control("ok");
        assertThat(rates(WEEK).statusCode()).isEqualTo(200);
    }

    @Test
    void anUnknownModeIsRefused() throws Exception {
        assertThat(put("{\"mode\":\"broken\"}").statusCode()).isEqualTo(400);
        assertThat(rates(WEEK).statusCode()).isEqualTo(200);
    }

    private void control(String mode) throws Exception {
        assertThat(put("{\"mode\":\"" + mode + "\"}").statusCode()).isEqualTo(204);
    }

    private HttpResponse<String> put(String body) throws Exception {
        return send(
                HttpRequest.newBuilder(uri("/control/nbp"))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(body)));
    }

    private HttpResponse<String> rates(String path) throws Exception {
        return send(
                HttpRequest.newBuilder(uri("/nbp/api/exchangerates/rates/a/" + path))
                        .timeout(Duration.ofSeconds(1)));
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private static HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
