package erp.tax.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxBasis;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TaxPolicyTest {

    private static final CountryCode GERMANY = new CountryCode("DE");

    /** Not in the order of time, because nobody promises any. */
    private static final TaxPolicy POLICY =
            new TaxPolicy(
                    List.of(
                            rate(CountryCode.POLAND, VatCategory.STANDARD, "2027-01-01", "24"),
                            rate(CountryCode.POLAND, VatCategory.STANDARD, "2011-01-01", "23"),
                            rate(CountryCode.POLAND, VatCategory.REDUCED, "2011-01-01", "8"),
                            rate(GERMANY, VatCategory.STANDARD, "2011-01-01", "19")));

    @ParameterizedTest
    @CsvSource({
        "2011-01-01, 23",
        "2026-12-31, 23",
        "2027-01-01, 24",
        "2030-06-01, 24",
    })
    void theLatestRateThatHasStartedIsValid(LocalDate date, BigDecimal rate) {
        assertThat(POLICY.decide(date, CountryCode.POLAND, VatCategory.STANDARD))
                .isEqualTo(new TaxDecision(rate, CountryCode.POLAND, TaxBasis.DOMESTIC));
    }

    @Test
    void eachCategoryHasItsOwnRate() {
        var date = LocalDate.of(2027, 1, 1);

        assertThat(POLICY.decide(date, CountryCode.POLAND, VatCategory.REDUCED).rate())
                .isEqualByComparingTo("8");
    }

    @Test
    void aMissingRateIsABug() {
        assertThatThrownBy(() ->
                        POLICY.decide(
                                LocalDate.of(2010, 12, 31),
                                CountryCode.POLAND,
                                VatCategory.STANDARD))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("No standard VAT rate in PL on 2010-12-31");
        assertThatThrownBy(() ->
                        POLICY.decide(
                                LocalDate.of(2026, 1, 1), CountryCode.POLAND, VatCategory.ZERO))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aDeliveryAbroadIsNotDecidedByGuessing() {
        assertThatThrownBy(() ->
                        POLICY.decide(LocalDate.of(2026, 1, 1), GERMANY, VatCategory.STANDARD))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static VatRate rate(
            CountryCode country, VatCategory category, String from, String rate) {
        return new VatRate(country, category, LocalDate.parse(from), new BigDecimal(rate));
    }
}
