package erp.sales.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.FieldError;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class OrderDraftTest {

    private static final UUID CUSTOMER = new UUID(0, 1);
    private static final UUID LAMP = new UUID(0, 2);
    private static final UUID CHAIR = new UUID(0, 3);
    private static final Address WAREHOUSE =
            new Address("Składowa 1", "30-002", "Kraków", CountryCode.POLAND);
    private static final Address.Input ADDRESS =
            new Address.Input("Długa 14", "31-147", "Kraków", "PL");
    private static final OrderLineDraft.Input LINE = new OrderLineDraft.Input(LAMP, 30, "10");

    private final Checks checks = new Checks();

    @Test
    void goodsGoToTheGivenAddress() {
        var draft = check(false, ADDRESS, LINE);

        assertThat(checks.failed()).isFalse();
        assertThat(draft.delivery())
                .isEqualTo(
                        new Delivery(
                                false,
                                new Address("Długa 14", "31-147", "Kraków", CountryCode.POLAND)));
        assertThat(draft.currency()).isEqualTo(Currency.EUR);
        assertThat(draft.lines()).hasSize(1);
        assertThat(draft.lines().getFirst().quantity()).isEqualTo(30);
    }

    @Test
    void aPickupIsAtTheWarehouseWhateverTheAddressSays() {
        var draft = check(true, new Address.Input("Hafenstraße 12", "", null, "XX"), LINE);

        assertThat(checks.failed()).isFalse();
        assertThat(draft.delivery()).isEqualTo(new Delivery(true, WAREHOUSE));
    }

    @Test
    void aCompanyMayGetTheGoodsInTheWholeEu() {
        var delivery =
                check(false, new Address.Input("Hafenstraße 12", "10115", "Berlin", "DE"), LINE)
                        .delivery();

        delivery.checkCustomer(checks, CustomerKind.COMPANY);
        assertThat(checks.failed()).isFalse();

        delivery.checkCustomer(checks, CustomerKind.PERSON);
        assertErrors(new FieldError("deliveryAddress.country", "tax.country_not_supported"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CH", "GB", "NO", "US"})
    void nobodyGetsTheGoodsOutsideTheEu(String country) {
        var delivery =
                check(false, new Address.Input("Main Street 1", "1000", "City", country), LINE)
                        .delivery();

        // Still one error, whoever the customer is.
        delivery.checkCustomer(checks, CustomerKind.PERSON);
        assertErrors(new FieldError("deliveryAddress.country", "tax.country_not_supported"));
    }

    /** One mistake is one error: an unknown country is not also an unsupported one. */
    @Test
    void anUnknownCountryHasOneError() {
        check(false, new Address.Input("Długa 14", "31-147", "Kraków", "XX"), LINE);

        assertErrors(new FieldError("deliveryAddress.country", "general.unknown_country"));
    }

    @Test
    void allErrorsComeAtOnce() {
        OrderDraft.check(
                checks,
                new OrderDraft.Input(
                        null, null, null, null, List.of(new OrderLineDraft.Input(null, null, "x"))),
                WAREHOUSE);

        assertErrors(
                new FieldError("customerId", "general.required"),
                new FieldError("currency", "general.required"),
                new FieldError("pickup", "general.required"),
                new FieldError("lines[0].productId", "general.required"),
                new FieldError("lines[0].quantity", "general.required"),
                new FieldError("lines[0].discount", "general.invalid_format"));
    }

    @Test
    void anAddressIsRequiredWithoutAPickup() {
        check(false, null, LINE);

        assertThat(checks.errors())
                .extracting(FieldError::field)
                .containsExactly(
                        "deliveryAddress.street",
                        "deliveryAddress.postalCode",
                        "deliveryAddress.city",
                        "deliveryAddress.country");
    }

    @Test
    void anOrderHasLines() {
        OrderLineDraft.check(checks, null);
        OrderLineDraft.check(checks, List.of());

        assertErrors(
                new FieldError("lines", "order.no_lines"),
                new FieldError("lines", "order.no_lines"));
    }

    @Test
    void anOrderHasAtMostAHundredLines() {
        OrderLineDraft.check(checks, differentLines(100));
        assertThat(checks.failed()).isFalse();

        OrderLineDraft.check(checks, differentLines(101));
        assertErrors(new FieldError("lines", "general.out_of_range"));
    }

    @Test
    void aRepeatedProductIsMarkedWhereItRepeats() {
        check(
                true,
                null,
                LINE,
                new OrderLineDraft.Input(CHAIR, 1, null),
                new OrderLineDraft.Input(LAMP, 1, null));

        assertErrors(new FieldError("lines[2].productId", "order.duplicate_product"));
    }

    @ParameterizedTest
    @CsvSource({"1, false", "1000000, false", "0, true", "-1, true", "1000001, true"})
    void aQuantityHasLimits(int quantity, boolean refused) {
        check(true, null, new OrderLineDraft.Input(LAMP, quantity, null));

        assertThat(checks.failed()).isEqualTo(refused);
        if (refused) {
            assertErrors(new FieldError("lines[0].quantity", "general.out_of_range"));
        }
    }

    @Test
    void anEmptyLineIsNotABug() {
        OrderLineDraft.check(checks, Collections.singletonList(null));

        assertErrors(
                new FieldError("lines[0].productId", "general.required"),
                new FieldError("lines[0].quantity", "general.required"));
    }

    @Test
    void anUnknownProductIsMarkedAtItsLine() {
        var lines =
                OrderLineDraft.check(
                        checks,
                        Arrays.asList(null, LINE, new OrderLineDraft.Input(CHAIR, 1, null)));
        var before = checks.errors().size();

        OrderLineDraft.checkProductsExist(checks, lines, Set.of(LAMP));

        assertThat(checks.errors().subList(before, checks.errors().size()))
                .containsExactly(new FieldError("lines[2].productId", "general.unknown_reference"));
    }

    private OrderDraft check(boolean pickup, Address.Input address, OrderLineDraft.Input... lines) {
        return OrderDraft.check(
                checks,
                new OrderDraft.Input(CUSTOMER, "EUR", pickup, address, List.of(lines)),
                WAREHOUSE);
    }

    private static List<OrderLineDraft.Input> differentLines(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> new OrderLineDraft.Input(new UUID(1, i), 1, null))
                .toList();
    }

    private void assertErrors(FieldError... errors) {
        assertThat(checks.errors()).containsExactly(errors);
    }
}
