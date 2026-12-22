package erp.purchasing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import erp.shared.domain.FieldError;
import erp.shared.domain.Money;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PurchaseOrderDraftTest {

    private static final UUID SUPPLIER = new UUID(0, 1);
    private static final UUID LAMP = new UUID(0, 2);
    private static final UUID CHAIR = new UUID(0, 3);

    private final Checks checks = new Checks();

    @Test
    void allErrorsComeAtOnce() {
        PurchaseOrderDraft.check(
                checks,
                new PurchaseOrderDraft.Input(
                        null, "PLN", Arrays.asList(null, line(LAMP, 0, "-1"), line(LAMP, 1, "x"))));

        assertErrors(
                new FieldError("supplierId", "general.required"),
                new FieldError("lines[0].productId", "general.required"),
                new FieldError("lines[0].quantity", "general.required"),
                new FieldError("lines[0].unitCost", "general.required"),
                new FieldError("lines[1].quantity", "general.out_of_range"),
                new FieldError("lines[1].unitCost", "general.out_of_range"),
                new FieldError("lines[2].productId", "purchase_order.duplicate_product"),
                new FieldError("lines[2].unitCost", "general.invalid_format"));
    }

    @Test
    void aPurchaseHasLines() {
        PurchaseOrderLineDraft.check(checks, Currency.PLN, null);
        PurchaseOrderLineDraft.check(checks, Currency.PLN, List.of());

        assertErrors(
                new FieldError("lines", "purchase_order.no_lines"),
                new FieldError("lines", "purchase_order.no_lines"));
    }

    @Test
    void aPurchaseHasAtMostAHundredLines() {
        PurchaseOrderLineDraft.check(checks, Currency.PLN, differentLines(100));
        assertThat(checks.failed()).isFalse();

        PurchaseOrderLineDraft.check(checks, Currency.PLN, differentLines(101));
        assertErrors(new FieldError("lines", "general.out_of_range"));
    }

    @ParameterizedTest
    @CsvSource({
        "1, 0, ",
        "1000000, 9999999.99, ",
        "1000001, 80.00, lines[0].quantity",
        "1, 10000000.00, lines[0].unitCost",
        "1, 0.001, lines[0].unitCost",
    })
    void aQuantityAndACostHaveLimits(int quantity, String cost, String wrongField) {
        PurchaseOrderLineDraft.check(checks, Currency.PLN, List.of(line(LAMP, quantity, cost)));

        if (wrongField == null) {
            assertErrors();
        } else {
            assertErrors(new FieldError(wrongField, "general.out_of_range"));
        }
    }

    @Test
    void theCostIsInTheCurrencyOfThePurchase() {
        PurchaseOrderLineDraft.check(
                checks,
                Currency.PLN,
                List.of(
                        new PurchaseOrderLineDraft.Input(
                                LAMP, 1, new Money.Input("80.00", "EUR"))));

        assertErrors(new FieldError("lines[0].unitCost", "general.currency_not_supported"));
    }

    @Test
    void anUnknownProductIsMarkedAtItsLine() {
        var lines =
                PurchaseOrderLineDraft.check(
                        checks,
                        Currency.PLN,
                        List.of(line(LAMP, 1, "80.00"), line(CHAIR, 1, "380.00")));

        PurchaseOrderLineDraft.checkProductsExist(checks, lines, Set.of(LAMP));

        assertErrors(new FieldError("lines[1].productId", "general.unknown_reference"));
    }

    @Test
    void theSameContentHasTheSameDigestHoweverTheCostIsTyped() {
        assertThat(digest(SUPPLIER, line(LAMP, 100, "80")))
                .isEqualTo(digest(SUPPLIER, line(LAMP, 100, "80.00")))
                // Saved with old purchases, so it may never change.
                .isEqualTo("646bc7ccdaa3d544ebce823f79daabaeda095a61ff3a1f85b801cd3069bedbb7");
    }

    @Test
    void anyDifferenceGivesAnotherDigest() {
        var lamp = line(LAMP, 100, "80.00");
        var chair = line(CHAIR, 1, "380.00");

        assertThat(
                        Stream.of(
                                digest(SUPPLIER, lamp, chair),
                                digest(SUPPLIER, chair, lamp),
                                digest(SUPPLIER, lamp),
                                digest(CHAIR, lamp),
                                digest(SUPPLIER, line(CHAIR, 100, "80.00")),
                                digest(SUPPLIER, line(LAMP, 101, "80.00")),
                                digest(SUPPLIER, line(LAMP, 100, "80.01")),
                                digest(SUPPLIER, "EUR", inEuro(LAMP, 100, "80.00"))))
                .doesNotHaveDuplicates();
    }

    private static String digest(UUID supplier, PurchaseOrderLineDraft.Input... lines) {
        return digest(supplier, "PLN", lines);
    }

    private static String digest(
            UUID supplier, String currency, PurchaseOrderLineDraft.Input... lines) {
        var checks = new Checks();
        var draft =
                PurchaseOrderDraft.check(
                        checks, new PurchaseOrderDraft.Input(supplier, currency, List.of(lines)));
        assertThat(checks.errors()).isEmpty();
        return draft.digest();
    }

    private static PurchaseOrderLineDraft.Input line(UUID product, int quantity, String cost) {
        return new PurchaseOrderLineDraft.Input(product, quantity, new Money.Input(cost, "PLN"));
    }

    private static PurchaseOrderLineDraft.Input inEuro(UUID product, int quantity, String cost) {
        return new PurchaseOrderLineDraft.Input(product, quantity, new Money.Input(cost, "EUR"));
    }

    private static List<PurchaseOrderLineDraft.Input> differentLines(int count) {
        return IntStream.range(0, count).mapToObj(i -> line(new UUID(1, i), 1, "1.00")).toList();
    }

    private void assertErrors(FieldError... errors) {
        assertThat(checks.errors()).containsExactly(errors);
    }
}
