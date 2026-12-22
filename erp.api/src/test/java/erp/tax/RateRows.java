package erp.tax;

import erp.testing.DatabaseSupport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;

/** The exchange rate for documents of today, written behind the application's back. */
public final class RateRows {

    public static final String TABLE = "246/A/NBP/2026";

    private RateRows() {}

    /** Replaces the previous one, as if another day had come. */
    public static LocalDate setRate(String rate) {
        var today = LocalDate.now(ZoneId.of("Europe/Warsaw"));
        var published = today.minusDays(1);
        removeRate();
        DatabaseSupport.ADMIN
                .sql(
                        "insert into app.exchange_rates"
                                + " (currency, document_day, rate, table_number, published_on)"
                                + " values ('EUR', ?, ?, ?, ?)")
                .params(today, new BigDecimal(rate), TABLE, published)
                .update();
        return published;
    }

    public static void removeRate() {
        DatabaseSupport.ADMIN.sql("delete from app.exchange_rates").update();
    }
}
