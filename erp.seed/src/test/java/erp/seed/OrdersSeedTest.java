package erp.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The procedures save what they get, so wrong sample data would stay in the database. */
class OrdersSeedTest {

    @Test
    void amountsAreCountedAsInTheApi() {
        for (var order : OrdersSeed.ORDERS) {
            for (var line : order.lines()) {
                var paid = new BigDecimal(100).subtract(line.discount()).movePointLeft(2);
                assertThat(line.net())
                        .as("%s of %s", line.product().sku(), order.customer().name())
                        .isEqualTo(
                                line.product()
                                        .price()
                                        .multiply(BigDecimal.valueOf(line.quantity()))
                                        .multiply(paid)
                                        .setScale(2, RoundingMode.HALF_UP));
            }
        }
    }

    @Test
    void inEuroThePriceIsConvertedBeforeItIsMultiplied() {
        var rate = new ExchangeRate(new BigDecimal("4.3000"), "1/A/NBP/2026", LocalDate.EPOCH);
        var order =
                OrdersSeed.ORDERS.stream()
                        .filter(OrdersSeed.Order::inEuro)
                        .findFirst()
                        .orElseThrow()
                        .at(rate);

        // 89.90 / 4.3 is 20.906..., and all 899.00 at once would be 209.07.
        assertThat(order.lines().getFirst().unitPrice()).isEqualTo("20.91");
        assertThat(order.netTotal()).isEqualTo("209.10");
    }

    @Test
    void ordersFollowTheRulesOfTheApi() {
        assertThat(OrdersSeed.ORDERS)
                .allSatisfy(order -> {
                    assertThat(order.customer().active()).isTrue();
                    // Goods go abroad only to a company.
                    if (!order.address().country().equals("PL")) {
                        assertThat(order.customer().kind()).isEqualTo("company");
                    }
                    assertThat(order.lines())
                            .extracting(line -> line.product().id())
                            .doesNotHaveDuplicates();
                    assertThat(order.lines()).allMatch(line -> line.product().active());
                });
    }

    @Test
    void theOpeningStockIsEnoughForAllOrdersAtOnce() {
        var left = new HashMap<UUID, Integer>();
        StockSeed.ITEMS.forEach(item -> left.put(item.productId(), item.pieces()));
        for (var order : OrdersSeed.ORDERS) {
            for (var line : order.lines()) {
                assertThat(left.merge(line.product().id(), -line.quantity(), Integer::sum))
                        .as(line.product().sku())
                        .isNotNegative();
            }
        }
    }
}
