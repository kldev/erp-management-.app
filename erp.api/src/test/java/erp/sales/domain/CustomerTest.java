package erp.sales.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.CountryCode;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.FieldError;
import erp.shared.domain.Result;
import erp.shared.domain.TaxNumber;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CustomerTest {

    private static final UUID ID = new UUID(0, 1);
    private static final Address.Input ADDRESS =
            new Address.Input("Długa 1", "30-001", "Kraków", "PL");
    private static final TaxNumber.Input TAX_NUMBER = new TaxNumber.Input("PL", "123-456-32-18");

    private final Checks checks = new Checks();
    private final Customer office = new Customer(ID, valid("company", TAX_NUMBER), true, 3);

    @Test
    void aCompanyHasATaxNumber() {
        var details = check("company", TAX_NUMBER);

        assertThat(checks.failed()).isFalse();
        assertThat(details)
                .isEqualTo(
                        new CustomerDetails(
                                CustomerKind.COMPANY,
                                "Biuro Plus",
                                new TaxNumber(CountryCode.POLAND, "1234563218"),
                                "biuro@example.com",
                                "+48 (12) 345-67-89",
                                new Address("Długa 1", "30-001", "Kraków", CountryCode.POLAND)));
    }

    @Test
    void aPersonHasNoTaxNumber() {
        assertThat(check("person", null).taxNumber()).isNull();
        // A form may send the country alone.
        assertThat(check("person", new TaxNumber.Input("PL", " ")).taxNumber()).isNull();
        assertThat(checks.failed()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", " - "})
    void aCompanyWithoutATaxNumber(String number) {
        check("company", new TaxNumber.Input(null, number));
        check("company", null);

        assertThat(checks.errors())
                .hasSize(2)
                .containsOnly(new FieldError("taxNumber.number", "customer.tax_number_required"));
    }

    @Test
    void aPersonWithATaxNumber() {
        check("person", TAX_NUMBER);

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("taxNumber.number", "customer.tax_number_not_allowed"));
    }

    @Test
    void theNumberOfACompanyIsCheckedInItsCountry() {
        check("company", new TaxNumber.Input("PL", "1234563217"));
        check("company", new TaxNumber.Input("XX", "1234563218"));
        check("company", new TaxNumber.Input(null, "1234563218"));

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("taxNumber.number", "general.invalid_tax_number"),
                        new FieldError("taxNumber.country", "general.unknown_country"),
                        new FieldError("taxNumber.country", "general.required"));
    }

    @ParameterizedTest
    @CsvSource({
        ", general.required",
        "' ', general.required",
        "shop, general.invalid_format",
        "COMPANY, general.invalid_format"
    })
    void aWrongKindIsTheOnlyError(String kind, String code) {
        check(kind, TAX_NUMBER);

        assertThat(checks.errors()).containsExactly(new FieldError("kind", code));
    }

    @Test
    void theContactMayBeMissing() {
        var details =
                CustomerDetails.check(
                        checks,
                        new CustomerDetails.Input("person", "Ewa", null, null, " ", ADDRESS));

        assertThat(checks.failed()).isFalse();
        assertThat(details.email()).isEmpty();
        assertThat(details.phone()).isEmpty();
    }

    @Test
    void theContactHasItsFormat() {
        contact("biuro", "12 345 ext. 6");
        contact("a".repeat(255), "1".repeat(31));

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("email", "general.invalid_format"),
                        new FieldError("phone", "general.invalid_format"),
                        new FieldError("email", "general.too_long"),
                        new FieldError("phone", "general.too_long"));
    }

    @Test
    void allErrorsAtOnce() {
        CustomerDetails.check(
                checks, new CustomerDetails.Input("company", null, null, "x", "x", null));

        assertThat(checks.errors())
                .extracting(FieldError::field)
                .containsExactly(
                        "name",
                        "taxNumber.number",
                        "email",
                        "phone",
                        "address.street",
                        "address.postalCode",
                        "address.city",
                        "address.country");
    }

    @Test
    void aNewCustomerIsActive() {
        assertThat(Customer.create(ID, office.details()))
                .isEqualTo(new Customer(ID, office.details(), true, 1));
    }

    @Test
    void theKindMayChangeBothWays() {
        var person = valid("person", null);

        assertThat(office.change(person)).isEqualTo(Result.ok(new Customer(ID, person, true, 3)));
        assertThat(new Customer(ID, person, true, 3).change(office.details()))
                .isEqualTo(Result.ok(office));
    }

    @Test
    void theIdentityChangesAlone() {
        var details = office.details();
        var person = CustomerIdentity.check(checks, "person", " Jan Nowak ", null);
        var same = CustomerIdentity.check(checks, "company", "Biuro Plus", TAX_NUMBER);

        assertThat(checks.failed()).isFalse();
        assertThat(value(office.changeIdentity(person)).details())
                .isEqualTo(
                        new CustomerDetails(
                                CustomerKind.PERSON,
                                "Jan Nowak",
                                null,
                                details.email(),
                                details.phone(),
                                details.address()));
        assertThat(office.changeIdentity(same)).isEqualTo(Result.ok(office));
    }

    @Test
    void theContactAndTheAddressChangeAlone() {
        var details = office.details();
        var address = new Address("Krótka 2", "80-001", "Gdańsk", CountryCode.POLAND);

        assertThat(value(office.changeEmail("nowy@example.com")).details())
                .isEqualTo(details.withEmail("nowy@example.com"))
                .isNotEqualTo(details);
        assertThat(value(office.changePhone("")).details())
                .isEqualTo(details.withPhone(""))
                .isNotEqualTo(details);
        assertThat(value(office.changeAddress(address)).details())
                .isEqualTo(
                        new CustomerDetails(
                                details.kind(),
                                details.name(),
                                details.taxNumber(),
                                details.email(),
                                details.phone(),
                                address));
        assertThat(office.changeEmail(details.email())).isEqualTo(Result.ok(office));
        assertThat(office.changePhone(details.phone())).isEqualTo(Result.ok(office));
        assertThat(office.changeAddress(details.address())).isEqualTo(Result.ok(office));
    }

    @Test
    void repetitionChangesNothingAlsoWithAnotherSpellingOfTheNumber() {
        var same = valid("company", new TaxNumber.Input("PL", "PL1234563218"));

        assertThat(office.change(same)).isEqualTo(Result.ok(office));
        assertThat(office.activate()).isEqualTo(Result.ok(office));
    }

    @Test
    void anInactiveCustomerCanBeChangedAndActivated() {
        var inactive = new Customer(ID, office.details(), false, 3);
        var person = valid("person", null);

        assertThat(office.deactivate()).isEqualTo(Result.ok(inactive));
        assertThat(inactive.deactivate()).isEqualTo(Result.ok(inactive));
        assertThat(inactive.change(person))
                .isEqualTo(Result.ok(new Customer(ID, person, false, 3)));
        assertThat(inactive.activate()).isEqualTo(Result.ok(office));
    }

    private static Customer value(Result<Customer> result) {
        return ((Result.Ok<Customer>) result).value();
    }

    private CustomerDetails check(String kind, TaxNumber.Input taxNumber) {
        return CustomerDetails.check(checks, input(kind, taxNumber));
    }

    private void contact(String email, String phone) {
        CustomerDetails.check(
                checks, new CustomerDetails.Input("person", "Ewa", null, email, phone, ADDRESS));
    }

    private static CustomerDetails valid(String kind, TaxNumber.Input taxNumber) {
        return CustomerDetails.check(new Checks(), input(kind, taxNumber));
    }

    private static CustomerDetails.Input input(String kind, TaxNumber.Input taxNumber) {
        return new CustomerDetails.Input(
                kind,
                " Biuro Plus ",
                taxNumber,
                "biuro@example.com",
                "+48 (12) 345-67-89",
                ADDRESS);
    }
}
