package erp.tax.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.hibernate.annotations.Immutable;

/** A row of the view app.exchange_rate_list. Read only. */
@Entity
@Immutable
@IdClass(ExchangeRateListRow.Key.class)
@Table(schema = "app", name = "exchange_rate_list")
class ExchangeRateListRow {

    record Key(String currency, LocalDate documentDay) {}

    @Id String currency;
    @Id LocalDate documentDay;

    BigDecimal rate;
    String tableNumber;
    LocalDate publishedOn;

    protected ExchangeRateListRow() {}
}
