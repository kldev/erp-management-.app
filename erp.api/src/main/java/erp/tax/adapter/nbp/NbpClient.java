package erp.tax.adapter.nbp;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.tax.application.NationalBank;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Average rates, table A, of the National Bank of Poland. */
@Component
class NbpClient implements NationalBank {

    private static final Duration CONNECT_LIMIT = Duration.ofSeconds(2);
    private static final Duration ANSWER_LIMIT = Duration.ofSeconds(5);

    record Answer(String code, List<Rate> rates) {}

    record Rate(String no, LocalDate effectiveDate, BigDecimal mid) {}

    private final RestClient http;

    @Autowired
    NbpClient(@Value("${erp.nbp-url}") String url) {
        this(url, ANSWER_LIMIT);
    }

    /** A wrong address stops the application, because no later try could help. */
    NbpClient(String url, Duration answerLimit) {
        var address = URI.create(url);
        if (address.getHost() == null || !List.of("http", "https").contains(address.getScheme())) {
            throw new IllegalStateException("Wrong erp.nbp-url: " + url);
        }
        var requests =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().connectTimeout(CONNECT_LIMIT).build());
        requests.setReadTimeout(answerLimit);
        http = RestClient.builder().baseUrl(url).requestFactory(requests).build();
    }

    @Override
    public List<ExchangeRate> published(Currency currency, LocalDate from, LocalDate to) {
        try {
            var answer =
                    http.get()
                            .uri(
                                    "/api/exchangerates/rates/a/{code}/{from}/{to}/?format=json",
                                    currency.name().toLowerCase(Locale.ROOT),
                                    from,
                                    to)
                            .retrieve()
                            .body(Answer.class);
            return toRates(currency, answer);
        } catch (RuntimeException e) {
            // Whatever is wrong with the answer, only a later one can help.
            throw new NoRatesException("No exchange rates from the national bank", e);
        }
    }

    private static List<ExchangeRate> toRates(Currency currency, Answer answer) {
        if (answer == null || !currency.name().equals(answer.code())) {
            throw new IllegalArgumentException("Not an answer about " + currency);
        }
        return answer.rates().stream()
                .map(rate ->
                        new ExchangeRate(currency, rate.mid(), rate.no(), rate.effectiveDate()))
                .toList();
    }
}
