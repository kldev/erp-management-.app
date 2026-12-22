package erp.tax.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.shared.domain.CountryCode;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.TaxBasis;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
import erp.shared.domain.VatNumberStatus;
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
        assertThat(POLICY.decide(date, TaxedSale.inPoland(), VatCategory.STANDARD))
                .isEqualTo(new TaxDecision(rate, CountryCode.POLAND, TaxBasis.DOMESTIC));
    }

    @Test
    void eachCategoryHasItsOwnRate() {
        var date = LocalDate.of(2027, 1, 1);

        assertThat(POLICY.decide(date, TaxedSale.inPoland(), VatCategory.REDUCED).rate())
                .isEqualByComparingTo("8");
    }

    @Test
    void aMissingRateIsABug() {
        assertThatThrownBy(() ->
                        POLICY.decide(
                                LocalDate.of(2010, 12, 31),
                                TaxedSale.inPoland(),
                                VatCategory.STANDARD))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("No standard VAT rate in PL on 2010-12-31");
        assertThatThrownBy(() ->
                        POLICY.decide(
                                LocalDate.of(2026, 1, 1), TaxedSale.inPoland(), VatCategory.ZERO))
                .isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest(name = "{0} from {1} to {2}, number {3}: {4}%")
    @CsvSource({
        // Goods that stay in Poland, also collected by a foreign customer.
        "company, PL, PL, NOT_CHECKED, 23, domestic",
        "person, , PL, NOT_CHECKED, 23, domestic",
        "company, DE, PL, VALID, 23, domestic",
        // Goods for a company in another EU country. The number may come from a third one.
        "company, DE, DE, VALID, 0, intra_eu_supply",
        "company, BE, BE, VALID, 0, intra_eu_supply",
        "company, DE, BE, VALID, 0, intra_eu_supply",
        "company, GR, GR, VALID, 0, intra_eu_supply",
        "company, DE, DE, INVALID, 23, domestic",
        "company, BE, BE, INVALID, 23, domestic",
        "company, DE, DE, NOT_CHECKED, 23, domestic",
        // A company without a number of another EU country, whatever somebody says about it.
        "company, PL, DE, VALID, 23, domestic",
        "company, CH, DE, VALID, 23, domestic",
    })
    void theDeliveryAndTheVatNumberDecide(
            String kind,
            String numberCountry,
            String delivery,
            VatNumberStatus status,
            BigDecimal rate,
            String basis) {
        var sale = sale(kind, numberCountry, delivery, status);

        assertThat(POLICY.decide(LocalDate.of(2026, 12, 22), sale, VatCategory.STANDARD))
                .isEqualTo(
                        new TaxDecision(
                                rate, CountryCode.POLAND, TaxBasis.of(basis).orElseThrow()));
    }

    @Test
    void theSupplyToAnotherEuCountryHasNoVatInAnyCategory() {
        var sale = sale("company", "DE", "DE", VatNumberStatus.VALID);

        assertThat(VatCategory.values())
                .allSatisfy(category ->
                        assertThat(POLICY.decide(LocalDate.of(2026, 1, 1), sale, category))
                                .isEqualTo(
                                        new TaxDecision(
                                                BigDecimal.ZERO,
                                                CountryCode.POLAND,
                                                TaxBasis.INTRA_EU_SUPPLY)));
    }

    @ParameterizedTest
    @CsvSource({"person, , DE", "person, , CH", "company, DE, CH", "company, PL, US"})
    void aDeliveryWithoutRulesIsNotDecidedByGuessing(
            String kind, String numberCountry, String delivery) {
        var sale = sale(kind, numberCountry, delivery, VatNumberStatus.VALID);

        assertThatThrownBy(
                        () -> POLICY.decide(LocalDate.of(2026, 1, 1), sale, VatCategory.STANDARD))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({
        "company, DE, DE, true",
        "company, DE, BE, true",
        "company, DE, PL, false",
        "company, PL, DE, false",
        "company, CH, DE, false",
        "person, , DE, false",
    })
    void onlySomeSalesNeedTheVatNumber(
            String kind, String numberCountry, String delivery, boolean needed) {
        assertThat(
                        sale(kind, numberCountry, delivery, VatNumberStatus.NOT_CHECKED)
                                .needsVatNumber())
                .isEqualTo(needed);
    }

    private static TaxedSale sale(
            String kind, String numberCountry, String delivery, VatNumberStatus status) {
        return new TaxedSale(
                new CountryCode(delivery),
                CustomerKind.of(kind).orElseThrow(),
                numberCountry == null ? null : new CountryCode(numberCountry),
                status);
    }

    private static VatRate rate(
            CountryCode country, VatCategory category, String from, String rate) {
        return new VatRate(country, category, LocalDate.parse(from), new BigDecimal(rate));
    }
}
