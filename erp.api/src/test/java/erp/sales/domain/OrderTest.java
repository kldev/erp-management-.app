package erp.sales.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Address;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import erp.shared.domain.Refusal;
import erp.shared.domain.Result;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OrderTest {

    private static final UUID ID = new UUID(0, 1);
    private static final Address ADDRESS =
            new Address("Długa 14", "31-147", "Kraków", CountryCode.POLAND);
    private static final Customer OFFICE =
            new Customer(
                    new UUID(0, 2),
                    new CustomerDetails(CustomerKind.PERSON, "Anna", null, "", "", ADDRESS),
                    true,
                    1);
    private static final SoldProduct LAMP = product(3, "LMP-001", "129.99", true);
    private static final SoldProduct PEN = product(4, "BIU-002", "2.49", true);
    private static final SoldProduct OLD_LAMP = product(5, "LMP-004", "14.99", false);

    @Test
    void aNewOrderCopiesTheProductsAndCountsTheTotal() {
        var order = created(create(OFFICE, line(LAMP, 30, "10"), line(PEN, 3, "0")));

        assertThat(order.customerId()).isEqualTo(OFFICE.id());
        assertThat(order.lines())
                .containsExactly(
                        new OrderLine(
                                LAMP.id(),
                                "LMP-001",
                                "Product LMP-001",
                                VatCategory.STANDARD,
                                30,
                                pln("129.99"),
                                discount("10"),
                                pln("3509.73")),
                        new OrderLine(
                                PEN.id(),
                                "BIU-002",
                                "Product BIU-002",
                                VatCategory.STANDARD,
                                3,
                                pln("2.49"),
                                Discount.NONE,
                                pln("7.47")));
        assertThat(order.netTotal()).isEqualTo(pln("3517.20"));
    }

    @ParameterizedTest
    @CsvSource({
        // The price of one piece after the discount would be 116.991.
        "129.99, 30, 10, 3509.73",
        "0.01, 1, 50, 0.01",
        "0.01, 1, 50.01, 0.00",
        "0.05, 3, 10, 0.14",
        "10.00, 3, 33.33, 20.00",
        "129.99, 1, 100, 0.00",
        "9999999.99, 1000000, 0, 9999999990000.00"
    })
    void aLineIsRoundedOnceAndHalvesGoUp(String price, int quantity, String discount, String net) {
        var product = product(6, "SKU", price, true);

        assertThat(OrderLine.of(product, quantity, discount(discount)).net()).isEqualTo(pln(net));
    }

    /** Rounding the sum of exact amounts would give 0.01. */
    @Test
    void theTotalIsTheSumOfRoundedLines() {
        var cheap = product(6, "SKU", "0.01", true);
        var line = OrderLine.of(cheap, 1, discount("50"));

        assertThat(OrderLine.total(List.of(line, line))).isEqualTo(pln("0.02"));
    }

    @Test
    void pricesInEuroAreRoundedBeforeTheQuantityAndTheDiscount() {
        var rate = rate("4.3");
        var order = created(create(OFFICE, Currency.EUR, Optional.of(rate), line(LAMP, 30, "10")));

        assertThat(order.exchangeRate()).isEqualTo(rate);
        assertThat(order.lines().getFirst().unitPrice()).isEqualTo(euro("30.23"));
        // Counted from the exact price it would be 816.22.
        assertThat(order.netTotal()).isEqualTo(euro("816.21"));
    }

    @Test
    void withoutARateThereIsNoOrderInEuro() {
        assertRefused(
                create(OFFICE, Currency.EUR, Optional.empty(), line(LAMP, 1, "0")),
                GeneralErrors.EXCHANGE_RATE_MISSING);
        assertRefused(
                create(OFFICE, Currency.EUR, Optional.empty(), line(OLD_LAMP, 1, "0")),
                OrderErrors.PRODUCT_INACTIVE);
    }

    @Test
    void anInactiveCustomerGetsNoNewOrder() {
        var inactive = new Customer(OFFICE.id(), OFFICE.details(), false, 1);

        assertRefused(create(inactive, line(OLD_LAMP, 1, "0")), OrderErrors.CUSTOMER_INACTIVE);
    }

    @Test
    void anInactiveProductIsNotSold() {
        assertRefused(
                create(OFFICE, line(LAMP, 1, "0"), line(OLD_LAMP, 1, "0")),
                OrderErrors.PRODUCT_INACTIVE);
    }

    /** Every move from every status. A repeated one is a success that changes nothing. */
    @ParameterizedTest
    @CsvSource({
        "PENDING, SHIPPED, SHIPPED",
        "PENDING, DELIVERED, order.not_shipped",
        "PENDING, CANCELLED, CANCELLED",
        "SHIPPED, SHIPPED, SHIPPED",
        "SHIPPED, DELIVERED, DELIVERED",
        "SHIPPED, CANCELLED, order.not_pending",
        "DELIVERED, SHIPPED, order.not_pending",
        "DELIVERED, DELIVERED, DELIVERED",
        "DELIVERED, CANCELLED, order.not_pending",
        "CANCELLED, SHIPPED, order.not_pending",
        "CANCELLED, DELIVERED, order.not_shipped",
        "CANCELLED, CANCELLED, CANCELLED"
    })
    void anOrderMovesOnlyForward(OrderStatus from, OrderStatus to, String expected) {
        var order = order(from);
        Function<Order, Result<Order>> move =
                switch (to) {
                    case SHIPPED -> Order::ship;
                    case DELIVERED -> Order::deliver;
                    case CANCELLED -> Order::cancel;
                    case PENDING -> throw new IllegalArgumentException();
                };

        switch (move.apply(order)) {
            case Result.Ok<Order>(var moved) ->
                    assertThat(moved).isEqualTo(order(OrderStatus.valueOf(expected)));
            case Result.Refused<Order>(var refusal) ->
                    assertThat(refusal.code()).isEqualTo(expected);
        }
    }

    /** The status comes first, because without the invoice the order would still be refused. */
    @ParameterizedTest
    @CsvSource({
        "PENDING, order.has_active_invoice",
        "SHIPPED, order.not_pending",
        "DELIVERED, order.not_pending",
    })
    void anInvoicedOrderIsNotCancelled(OrderStatus status, String expected) {
        assertThat(invoiced(status).cancel())
                .isInstanceOfSatisfying(
                        Result.Refused.class,
                        refused -> assertThat(refused.refusal().code()).isEqualTo(expected));
    }

    @Test
    void anInvoicedOrderIsShippedAndDelivered() {
        assertThat(invoiced(OrderStatus.PENDING).ship())
                .isEqualTo(Result.ok(invoiced(OrderStatus.SHIPPED)));
        assertThat(invoiced(OrderStatus.SHIPPED).deliver())
                .isEqualTo(Result.ok(invoiced(OrderStatus.DELIVERED)));
    }

    @Test
    void aRepeatedRequestIsRecognizedAlsoAfterAMove() {
        var same =
                new OrderDraft(
                        OFFICE.id(),
                        Currency.PLN,
                        new Delivery(false, ADDRESS),
                        List.of(line(LAMP, 1, "0")));

        assertThat(order(OrderStatus.PENDING).isResultOf(same)).isTrue();
        assertThat(order(OrderStatus.CANCELLED).isResultOf(same)).isTrue();
    }

    @Test
    void anotherContentIsAnotherRequest() {
        var delivery = new Delivery(false, ADDRESS);
        var lines = List.of(line(LAMP, 1, "0"));
        var elsewhere = new Address("Długa 15", "31-147", "Kraków", CountryCode.POLAND);

        assertThat(
                        List.of(
                                new OrderDraft(new UUID(9, 9), Currency.PLN, delivery, lines),
                                new OrderDraft(
                                        OFFICE.id(),
                                        Currency.PLN,
                                        new Delivery(true, ADDRESS),
                                        lines),
                                new OrderDraft(
                                        OFFICE.id(),
                                        Currency.PLN,
                                        new Delivery(false, elsewhere),
                                        lines),
                                new OrderDraft(
                                        OFFICE.id(),
                                        Currency.PLN,
                                        delivery,
                                        List.of(line(LAMP, 2, "0"))),
                                new OrderDraft(
                                        OFFICE.id(),
                                        Currency.PLN,
                                        delivery,
                                        List.of(line(LAMP, 1, "5"))),
                                new OrderDraft(
                                        OFFICE.id(),
                                        Currency.PLN,
                                        delivery,
                                        List.of(line(PEN, 1, "0"))),
                                new OrderDraft(OFFICE.id(), Currency.EUR, delivery, lines)))
                .noneMatch(order(OrderStatus.PENDING)::isResultOf);
    }

    /** The address of the warehouse may change between the two requests. */
    @Test
    void aRepeatedPickupIsRecognizedWhateverTheWarehouse() {
        var moved = new Address("Nowa 1", "30-003", "Kraków", CountryCode.POLAND);
        var order =
                order(
                        OrderStatus.PENDING,
                        new Delivery(true, ADDRESS),
                        OrderLine.of(LAMP, 1, Discount.NONE));
        var draft =
                new OrderDraft(
                        OFFICE.id(),
                        Currency.PLN,
                        new Delivery(true, moved),
                        List.of(line(LAMP, 1, "0")));

        assertThat(order.isResultOf(draft)).isTrue();
    }

    private static Order order(OrderStatus status) {
        var line = OrderLine.of(LAMP, 1, Discount.NONE);
        return order(status, new Delivery(false, ADDRESS), line);
    }

    private static Order invoiced(OrderStatus status) {
        var order = order(status);
        return new Order(
                order.id(),
                order.number(),
                order.customerId(),
                status,
                order.delivery(),
                order.lines(),
                true,
                order.version());
    }

    private static Order order(OrderStatus status, Delivery delivery, OrderLine line) {
        return new Order(
                ID, "SO-2026-00001", OFFICE.id(), status, delivery, List.of(line), false, 7);
    }

    private static Result<NewOrder> create(Customer customer, OrderLineDraft... lines) {
        return create(customer, Currency.PLN, Optional.empty(), lines);
    }

    private static Result<NewOrder> create(
            Customer customer,
            Currency currency,
            Optional<ExchangeRate> rate,
            OrderLineDraft... lines) {
        var draft =
                new OrderDraft(
                        customer.id(), currency, new Delivery(false, ADDRESS), List.of(lines));
        return NewOrder.create(
                ID,
                draft,
                customer,
                Map.of(LAMP.id(), LAMP, PEN.id(), PEN, OLD_LAMP.id(), OLD_LAMP),
                rate);
    }

    private static NewOrder created(Result<NewOrder> result) {
        assertThat(result).isInstanceOf(Result.Ok.class);
        return ((Result.Ok<NewOrder>) result).value();
    }

    private static void assertRefused(Result<NewOrder> result, Refusal refusal) {
        assertThat(result).isEqualTo(Result.refused(refusal));
    }

    private static OrderLineDraft line(SoldProduct product, int quantity, String discount) {
        return new OrderLineDraft(product.id(), quantity, discount(discount));
    }

    private static SoldProduct product(int id, String sku, String price, boolean active) {
        return new SoldProduct(
                new UUID(0, id), sku, "Product " + sku, pln(price), VatCategory.STANDARD, active);
    }

    private static Discount discount(String percent) {
        return new Discount(new BigDecimal(percent));
    }

    private static ExchangeRate rate(String rate) {
        return new ExchangeRate(
                Currency.EUR, new BigDecimal(rate), "1/A/NBP/2026", LocalDate.of(2026, 1, 2));
    }

    private static Money euro(String amount) {
        return new Money(new BigDecimal(amount), Currency.EUR);
    }

    private static Money pln(String amount) {
        return new Money(new BigDecimal(amount), Currency.PLN);
    }
}
