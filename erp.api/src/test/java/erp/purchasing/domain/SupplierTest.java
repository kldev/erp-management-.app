package erp.purchasing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.CountryCode;
import erp.shared.domain.FieldError;
import erp.shared.domain.Result;
import erp.shared.domain.TaxNumber;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SupplierTest {

    private static final UUID ID = new UUID(0, 1);
    private static final Address.Input ADDRESS =
            new Address.Input("Jasna 5", "40-001", "Katowice", "PL");

    private final Checks checks = new Checks();
    private final Supplier light = new Supplier(ID, valid(" Światło ", "123-456-32-18"), true, 3);

    @Test
    void dataAreCleanedBeforeTheyAreSaved() {
        assertThat(light.details())
                .isEqualTo(
                        new SupplierDetails(
                                new SupplierIdentity(
                                        "Światło", new TaxNumber(CountryCode.POLAND, "1234563218")),
                                "biuro@example.com",
                                "+48 32 123",
                                new Address("Jasna 5", "40-001", "Katowice", CountryCode.POLAND)));
    }

    @Test
    void theContactMayBeMissing() {
        var details =
                SupplierDetails.check(
                        checks,
                        new SupplierDetails.Input(
                                "Światło",
                                new TaxNumber.Input("DE", "123456789"),
                                null,
                                " ",
                                ADDRESS));

        assertThat(checks.failed()).isFalse();
        assertThat(details.email()).isEmpty();
        assertThat(details.phone()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "PL, , taxNumber.number, general.required",
        "PL, 1234563217, taxNumber.number, general.invalid_tax_number",
        "XX, 1234563218, taxNumber.country, general.unknown_country",
        ", 1234563218, taxNumber.country, general.required",
    })
    void theTaxNumberIsRequiredAndCheckedInItsCountry(
            String country, String number, String field, String code) {
        SupplierDetails.check(
                checks,
                new SupplierDetails.Input(
                        "Światło", new TaxNumber.Input(country, number), "", "", ADDRESS));

        assertThat(checks.errors()).containsExactly(new FieldError(field, code));
    }

    @Test
    void allErrorsAtOnce() {
        SupplierDetails.check(checks, new SupplierDetails.Input(null, null, "x", "x", null));

        assertThat(checks.errors())
                .extracting(FieldError::field)
                .containsExactly(
                        "name",
                        "taxNumber.country",
                        "taxNumber.number",
                        "email",
                        "phone",
                        "address.street",
                        "address.postalCode",
                        "address.city",
                        "address.country");
    }

    @Test
    void aNewSupplierIsActive() {
        assertThat(Supplier.create(ID, light.details()))
                .isEqualTo(new Supplier(ID, light.details(), true, 1));
    }

    @Test
    void eachPartChangesAlone() {
        var details = light.details();
        var identity =
                SupplierIdentity.check(
                        checks, " Światło Plus ", new TaxNumber.Input("DE", "123456789"));
        var address = new Address("Krótka 2", "80-001", "Gdańsk", CountryCode.POLAND);

        assertThat(checks.failed()).isFalse();
        assertThat(value(light.changeIdentity(identity)).details())
                .isEqualTo(
                        new SupplierDetails(
                                new SupplierIdentity(
                                        "Światło Plus",
                                        new TaxNumber(new CountryCode("DE"), "123456789")),
                                details.email(),
                                details.phone(),
                                details.address()));
        assertThat(value(light.changeEmail("nowy@example.com")).details())
                .isEqualTo(
                        new SupplierDetails(
                                details.identity(),
                                "nowy@example.com",
                                details.phone(),
                                details.address()));
        assertThat(value(light.changePhone("")).details())
                .isEqualTo(
                        new SupplierDetails(
                                details.identity(), details.email(), "", details.address()));
        assertThat(value(light.changeAddress(address)).details())
                .isEqualTo(
                        new SupplierDetails(
                                details.identity(), details.email(), details.phone(), address));
    }

    @Test
    void repetitionChangesNothingAlsoWithAnotherSpellingOfTheNumber() {
        var same =
                SupplierIdentity.check(
                        checks, "Światło", new TaxNumber.Input("PL", "PL1234563218"));
        var details = light.details();

        assertThat(light.changeIdentity(same)).isEqualTo(Result.ok(light));
        assertThat(light.changeEmail(details.email())).isEqualTo(Result.ok(light));
        assertThat(light.changePhone(details.phone())).isEqualTo(Result.ok(light));
        assertThat(light.changeAddress(details.address())).isEqualTo(Result.ok(light));
        assertThat(light.activate()).isEqualTo(Result.ok(light));
    }

    @Test
    void anInactiveSupplierCanBeChangedAndActivated() {
        var inactive = new Supplier(ID, light.details(), false, 3);

        assertThat(light.deactivate()).isEqualTo(Result.ok(inactive));
        assertThat(inactive.deactivate()).isEqualTo(Result.ok(inactive));
        assertThat(value(inactive.changePhone("")).active()).isFalse();
        assertThat(inactive.activate()).isEqualTo(Result.ok(light));
    }

    private static Supplier value(Result<Supplier> result) {
        return ((Result.Ok<Supplier>) result).value();
    }

    private static SupplierDetails valid(String name, String number) {
        var checks = new Checks();
        var details =
                SupplierDetails.check(
                        checks,
                        new SupplierDetails.Input(
                                name,
                                new TaxNumber.Input("PL", number),
                                "biuro@example.com",
                                "+48 32 123",
                                ADDRESS));
        assertThat(checks.errors()).isEmpty();
        return details;
    }
}
