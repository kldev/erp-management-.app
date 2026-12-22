package erp.tax.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.hibernate.annotations.Immutable;

/** A row of the view app.vat_rate_list. Read only. */
@Entity
@Immutable
@IdClass(VatRateListRow.Key.class)
@Table(schema = "app", name = "vat_rate_list")
class VatRateListRow {

    record Key(String country, String category, LocalDate validFrom) {}

    @Id String country;
    @Id String category;
    @Id LocalDate validFrom;

    BigDecimal rate;

    protected VatRateListRow() {}
}
