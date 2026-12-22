package erp.shared.adapter.web;

import erp.shared.domain.ExchangeRate;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** The rate fixed on a document. A text for the same reason as an amount. */
public record ExchangeRateBody(
        @Schema(description = "PLN for one unit of the currency", example = "4.3000") String rate,
        @Schema(
                        description = "Number of the table of the National Bank of Poland",
                        example = "246/A/NBP/2026")
                String table,
        @Schema(description = "When the table was published") LocalDate date) {

    /** Null for a document that has no rate. */
    public static ExchangeRateBody of(ExchangeRate rate) {
        return rate == null
                ? null
                : new ExchangeRateBody(
                        rate.rate().toPlainString(), rate.table(), rate.publishedOn());
    }
}
