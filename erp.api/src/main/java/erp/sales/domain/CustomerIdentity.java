package erp.sales.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.TaxNumber;

/**
 * Who the customer is. These three change together, because the kind says whether the tax number is
 * needed. The number is null for a person and only for a person.
 */
public record CustomerIdentity(CustomerKind kind, String name, TaxNumber taxNumber) {

    public static final int MAX_NAME = 200;

    /** The result is valid only when no check failed. */
    public static CustomerIdentity check(
            Checks checks, String kind, String name, TaxNumber.Input taxNumber) {
        var checked = CustomerKind.check(checks, "kind", kind).orElse(null);
        return new CustomerIdentity(
                checked,
                checks.text("name", name, MAX_NAME),
                checkTaxNumber(checks, checked, taxNumber));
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
}
