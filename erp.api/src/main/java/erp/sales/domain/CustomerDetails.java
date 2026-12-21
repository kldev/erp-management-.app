package erp.sales.domain;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.Email;
import erp.shared.domain.TaxNumber;
import java.util.regex.Pattern;

/** Checked data of a customer. The tax number is null for a person and only for a person. */
public record CustomerDetails(
        CustomerKind kind,
        String name,
        TaxNumber taxNumber,
        String email,
        String phone,
        Address address) {

    public static final int MAX_NAME = 200;
    public static final int MAX_PHONE = 30;
    private static final Pattern PHONE = Pattern.compile("[0-9 +()-]+");

    /** As it came in a request. */
    public record Input(
            String kind,
            String name,
            TaxNumber.Input taxNumber,
            String email,
            String phone,
            Address.Input address) {}

    /** The result is valid only when no check failed. */
    public static CustomerDetails check(Checks checks, Input input) {
        var kind = CustomerKind.check(checks, "kind", input.kind()).orElse(null);
        return new CustomerDetails(
                kind,
                checks.text("name", input.name(), MAX_NAME),
                checkTaxNumber(checks, kind, input.taxNumber()),
                isBlank(input.email()) ? "" : Email.check(checks, "email", input.email()),
                isBlank(input.phone()) ? "" : checks.code("phone", input.phone(), MAX_PHONE, PHONE),
                Address.check(checks, "address", input.address()));
    }

    /** Without a known kind it is not clear whether the number is needed, so it is not checked. */
    private static TaxNumber checkTaxNumber(
            Checks checks, CustomerKind kind, TaxNumber.Input input) {
        var missing = input == null || TaxNumber.withoutSeparators(input.number()).isEmpty();
        return switch (kind) {
            case COMPANY -> {
                if (missing) {
                    checks.add("taxNumber.number", SalesErrors.TAX_NUMBER_REQUIRED);
                    yield null;
                }
                yield TaxNumber.check(checks, "taxNumber", input);
            }
            case PERSON -> {
                if (!missing) {
                    checks.add("taxNumber.number", SalesErrors.TAX_NUMBER_NOT_ALLOWED);
                }
                yield null;
            }
            case null -> null;
        };
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
