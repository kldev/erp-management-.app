package erp.tax.domain;

import erp.shared.domain.ExchangeRate;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Rates of one currency published around the day of a document, in any order. */
public record PublishedRates(List<ExchangeRate> rates) {

    /** Longer than any row of weekends and holidays without a table. */
    private static final int DAYS_BACK = 10;

    public PublishedRates {
        rates = List.copyOf(rates);
    }

    /** The earliest table that may still count for documents of this day. */
    public static LocalDate firstDay(LocalDate documentDay) {
        return documentDay.minusDays(DAYS_BACK);
    }

    /**
     * The last rate published before the day, never one from the day itself. An older one than the
     * first day is not a rate for this document, even when there is no other.
     */
    public Optional<ExchangeRate> forDocumentsOf(LocalDate documentDay) {
        return rates.stream()
                .filter(rate -> rate.publishedOn().isBefore(documentDay))
                .filter(rate -> !rate.publishedOn().isBefore(firstDay(documentDay)))
                .max(Comparator.comparing(ExchangeRate::publishedOn));
    }
}
