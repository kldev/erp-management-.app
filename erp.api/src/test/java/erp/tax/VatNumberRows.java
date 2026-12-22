package erp.tax;

import erp.testing.DatabaseSupport;
import java.time.LocalDate;

/** Results of VIES, written behind the application's back. */
public final class VatNumberRows {

    private VatNumberRows() {}

    public static void addResult(String country, String number, LocalDate day, boolean valid) {
        DatabaseSupport.ADMIN
                .sql(
                        "insert into app.vat_number_checks (country, number, checked_on, valid, source)"
                                + " values (?, ?, ?, ?, 'vies')")
                .params(country, number, day, valid)
                .update();
    }
}
