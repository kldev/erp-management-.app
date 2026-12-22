package erp.seed;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

/** How many PLN one euro costs. The API fetches it, and this program only reads what is saved. */
record ExchangeRate(BigDecimal rate, String table, LocalDate publishedOn) {

    static final ZoneId POLAND = ZoneId.of("Europe/Warsaw");
    static final String MISSING = "no exchange rate for today yet, run again later";

    /** For documents of today. The API may not have fetched it yet. */
    static Optional<ExchangeRate> today(Database database) throws SQLException {
        return database.findRow(
                        """
                        select rate, table_number, published_on from app.exchange_rate_list
                        where currency = 'EUR' and document_day = ?
                        """,
                        LocalDate.now(POLAND))
                .map(ExchangeRate::from);
    }

    /** The one that the order has kept from its own day. */
    static ExchangeRate ofOrder(Database database, UUID order) throws SQLException {
        return database.findRow(
                        """
                        select exchange_rate, exchange_rate_table, exchange_rate_date
                        from app.order_list where id = ?
                        """,
                        order)
                .map(ExchangeRate::from)
                .orElseThrow();
    }

    private static ExchangeRate from(Object[] row) {
        return new ExchangeRate(
                (BigDecimal) row[0], (String) row[1], ((Date) row[2]).toLocalDate());
    }

    BigDecimal toPln(BigDecimal euro) {
        return euro.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    BigDecimal toEuro(BigDecimal pln) {
        return pln.divide(rate, 2, RoundingMode.HALF_UP);
    }
}
