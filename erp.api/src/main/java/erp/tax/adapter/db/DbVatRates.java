package erp.tax.adapter.db;

import erp.shared.domain.CountryCode;
import erp.shared.domain.VatCategory;
import erp.tax.application.VatRates;
import erp.tax.domain.VatRate;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class DbVatRates implements VatRates {

    private final VatRateListView rows;

    DbVatRates(VatRateListView rows) {
        this.rows = rows;
    }

    @Override
    public List<VatRate> findAll() {
        return rows.findAll().stream().map(DbVatRates::toRate).toList();
    }

    private static VatRate toRate(VatRateListRow row) {
        return new VatRate(
                new CountryCode(row.country),
                VatCategory.of(row.category).orElseThrow(),
                row.validFrom,
                row.rate);
    }
}
