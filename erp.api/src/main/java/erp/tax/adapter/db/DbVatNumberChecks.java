package erp.tax.adapter.db;

import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxNumber;
import erp.tax.VatNumberCheck;
import erp.tax.application.SavedVatNumberChecks;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class DbVatNumberChecks implements SavedVatNumberChecks {

    private final VatNumberCheckListView rows;
    private final JdbcClient db;

    DbVatNumberChecks(VatNumberCheckListView rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
    }

    @Override
    public Map<TaxNumber, VatNumberCheck> find(LocalDate day, Collection<TaxNumber> numbers) {
        var found = new HashMap<TaxNumber, VatNumberCheck>();
        if (numbers.isEmpty()) {
            return found;
        }
        var texts = numbers.stream().map(TaxNumber::number).distinct().toList();
        for (var row : rows.findByCheckedOnAndNumberIn(day, texts)) {
            found.put(
                    new TaxNumber(new CountryCode(row.country), row.number),
                    new VatNumberCheck(row.valid, row.checkedAt, row.confirmedByName, row.note));
        }
        found.keySet().retainAll(numbers);
        return found;
    }

    @Override
    public void save(LocalDate day, TaxNumber number, boolean valid) {
        db.sql("call app.vat_number_check_save(?, ?, ?, ?)")
                .params(number.country().value(), number.number(), day, valid)
                .update();
    }

    @Override
    public void confirm(LocalDate day, TaxNumber number, String note) {
        db.sql("call app.vat_number_confirm(?, ?, ?, ?)")
                .params(number.country().value(), number.number(), day, note)
                .update();
    }
}
