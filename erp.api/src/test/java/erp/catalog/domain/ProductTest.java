package erp.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Checks;
import erp.shared.domain.FieldError;
import erp.shared.domain.Money;
import erp.shared.domain.Result;
import erp.shared.domain.VatCategory;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProductTest {

    private static final UUID ID = new UUID(0, 1);
    private static final UUID LAMPS = new UUID(0, 2);
    private static final UUID CHAIRS = new UUID(0, 3);
    private static final Money.Input PRICE = new Money.Input("129.99", "PLN");

    private final Checks checks = new Checks();
    private final Product lamp = new Product(ID, details("LMP-001", LAMPS), true, 3);

    @Test
    void aNewProductIsActiveAndNeedsAnActiveCategory() {
        var details = details("LMP-001", LAMPS);

        assertThat(Product.create(ID, details, category(LAMPS, true)))
                .isEqualTo(Result.ok(new Product(ID, details, true, 1)));
        assertThat(Product.create(ID, details, category(LAMPS, false)))
                .isEqualTo(Result.refused(CatalogErrors.CATEGORY_INACTIVE));
    }

    @Test
    void aProductKeepsItsInactiveCategoryButCannotGetAnotherOne() {
        var renamed = details("LMP-002", LAMPS);

        assertThat(lamp.change(renamed, category(LAMPS, false)))
                .isEqualTo(Result.ok(new Product(ID, renamed, true, 3)));
        assertThat(lamp.change(details("LMP-001", CHAIRS), category(CHAIRS, false)))
                .isEqualTo(Result.refused(CatalogErrors.CATEGORY_INACTIVE));
    }

    @Test
    void repetitionChangesNothingAlsoWithAnotherSpellingOfThePrice() {
        var same = input("LMP-001", new Money.Input("0129.99", "PLN"), 20);

        assertThat(lamp.change(ProductDetails.check(checks, same), category(LAMPS, true)))
                .isEqualTo(Result.ok(lamp));
        assertThat(lamp.activate()).isEqualTo(Result.ok(lamp));
        assertThat(lamp.deactivate())
                .isEqualTo(Result.ok(new Product(ID, lamp.details(), false, 3)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"LMP-001", "a", "A.b_c/1-2", " LMP-001 "})
    void correctSku(String sku) {
        var details = ProductDetails.check(checks, input(sku, PRICE, 0));

        assertThat(checks.failed()).isFalse();
        assertThat(details.sku()).isEqualTo(sku.strip());
    }

    @ParameterizedTest
    @CsvSource({
        ", general.required",
        "LMP 001, general.invalid_format",
        "ŁMP-001, general.invalid_format",
        "LMP#1, general.invalid_format",
        "'LMP\u0000', general.invalid_format",
        "12345678901234567890123456789012345678901, general.too_long"
    })
    void aWrongSkuHasOneError(String sku, String code) {
        ProductDetails.check(checks, input(sku, PRICE, 0));

        assertThat(checks.errors()).containsExactly(new FieldError("sku", code));
    }

    @Test
    void allErrorsAtOnce() {
        ProductDetails.check(
                checks, new ProductDetails.Input(null, null, null, null, null, null, null, null));

        assertThat(checks.errors())
                .extracting(FieldError::field)
                .containsExactlyInAnyOrder(
                        "sku",
                        "name",
                        "categoryId",
                        "price",
                        "cost",
                        "vatCategory",
                        "lowStockThreshold");
        assertThat(checks.errors()).extracting(FieldError::code).containsOnly("general.required");
    }

    @Test
    void limitsOfNumbersAndTheVatCategory() {
        ProductDetails.check(checks, input("A", PRICE, 1_000_000));
        assertThat(checks.failed()).isFalse();

        ProductDetails.check(checks, input("A", PRICE, -1));
        ProductDetails.check(checks, input("A", PRICE, 1_000_001));
        VatCategory.check(checks, "vatCategory", "luxury");
        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("lowStockThreshold", "general.out_of_range"),
                        new FieldError("lowStockThreshold", "general.out_of_range"),
                        new FieldError("vatCategory", "tax.unknown_category"));
    }

    @Test
    void theDescriptionMayBeMissingAndHaveManyLines() {
        assertThat(checks.optionalLines("description", null, 10)).isEmpty();
        assertThat(checks.optionalLines("description", " a\r\n\tb ", 10)).isEqualTo("a\n\tb");
        assertThat(checks.failed()).isFalse();

        checks.optionalLines("description", "a\u0000", 10);
        checks.optionalLines("description", "a".repeat(11), 10);
        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("description", "general.invalid_format"),
                        new FieldError("description", "general.too_long"));
    }

    private static ProductDetails details(String sku, UUID category) {
        return ProductDetails.check(
                new Checks(),
                new ProductDetails.Input(
                        sku, "Desk lamp", "", category, PRICE, PRICE, "standard", 20));
    }

    private static ProductDetails.Input input(String sku, Money.Input price, int threshold) {
        return new ProductDetails.Input(
                sku, "Desk lamp", null, LAMPS, price, PRICE, "standard", threshold);
    }

    private static Category category(UUID id, boolean active) {
        return new Category(id, "Any", active, 1);
    }
}
