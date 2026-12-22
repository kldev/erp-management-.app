package erp.tax;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.application.Today;
import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxBasis;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
import erp.testing.DatabaseSupport;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TaxationIT extends DatabaseSupport {

    @Autowired Taxation taxation;
    @Autowired Today today;

    /** The rates come from a migration, so they are not cleaned before each test. */
    @AfterEach
    void removeTomorrowsRate() {
        ADMIN.sql("delete from app.vat_rates where valid_from > '2011-01-01'").update();
    }

    @Test
    void knowsPolishRates() {
        assertThat(
                        taxation.decide(
                                today.date(), TaxedSale.inPoland(), List.of(VatCategory.values())))
                .isEqualTo(
                        Map.of(
                                VatCategory.STANDARD, domestic("23"),
                                VatCategory.REDUCED, domestic("8"),
                                VatCategory.SUPER_REDUCED, domestic("5"),
                                VatCategory.ZERO, domestic("0")));
    }

    @Test
    void aNewRateIsARowWithItsFirstDay() {
        var tomorrow = today.date().plusDays(1);
        ADMIN.sql("insert into app.vat_rates values ('PL', 'standard', ?, 24.5)")
                .param(tomorrow)
                .update();
        // Lines of a document often share a category.
        var categories = List.of(VatCategory.STANDARD, VatCategory.STANDARD);

        assertThat(taxation.decide(today.date(), TaxedSale.inPoland(), categories))
                .isEqualTo(Map.of(VatCategory.STANDARD, domestic("23")));
        assertThat(taxation.decide(tomorrow, TaxedSale.inPoland(), categories))
                .isEqualTo(Map.of(VatCategory.STANDARD, domestic("24.5")));
    }

    private static TaxDecision domestic(String rate) {
        return new TaxDecision(new BigDecimal(rate), CountryCode.POLAND, TaxBasis.DOMESTIC);
    }
}
