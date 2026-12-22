package erp.tax.adapter.vies;

import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxNumber;
import erp.tax.adapter.http.OutsideService;
import erp.tax.application.VatNumberRegister;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** VIES, where the European Commission asks the country of a number whether it is valid. */
@Component
class ViesClient implements VatNumberRegister {

    record Question(String countryCode, String vatNumber) {}

    /** A failure also comes with the status 200, but then there is no country and no result. */
    record Answer(String countryCode, Boolean valid) {}

    private final RestClient http;

    @Autowired
    ViesClient(@Value("${erp.vies-url}") String url) {
        this(url, OutsideService.ANSWER_LIMIT);
    }

    ViesClient(String url, Duration answerLimit) {
        http = OutsideService.at("erp.vies-url", url, answerLimit);
    }

    @Override
    public boolean isValid(TaxNumber number) {
        try {
            var country = prefix(number.country());
            var response =
                    http.post()
                            .uri("/check-vat-number")
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(new Question(country, number.number()))
                            .retrieve()
                            .toEntity(Answer.class);
            var answer = response.getBody();
            // A redirect is not an error for the HTTP client.
            if (response.getStatusCode() != HttpStatus.OK
                    || answer == null
                    || answer.valid() == null
                    || !country.equals(answer.countryCode())) {
                throw new IllegalArgumentException("Not a result: " + answer);
            }
            return answer.valid();
        } catch (RuntimeException e) {
            // Whatever is wrong with the answer, only a later one can help.
            throw new NoAnswerException("No result from VIES", e);
        }
    }

    /** Greece is the only country with a prefix other than its code. */
    private static String prefix(CountryCode country) {
        return country.value().equals("GR") ? "EL" : country.value();
    }
}
