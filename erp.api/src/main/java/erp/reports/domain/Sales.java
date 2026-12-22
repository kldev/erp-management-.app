package erp.reports.domain;

import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Net amounts of what was sold in a period, in PLN. The customers and the products are only the
 * largest ones, and the rest is counted from the whole, so each table adds up to the same sum.
 */
public record Sales(
        Period period,
        long invoices,
        Money net,
        Money vat,
        Map<YearMonth, Money> byMonth,
        List<Customer> customers,
        List<Product> products,
        Money services) {

    /** So many customers and products have an own row. */
    public static final int LARGEST = 10;

    private static final Money ZERO = Money.zero(Currency.PLN);

    public record Month(YearMonth month, Money net) {}

    public record Customer(UUID id, String name, Money net) {}

    public record Product(String sku, String name, long pieces, Money net) {}

    public Money gross() {
        return net.plus(vat);
    }

    /** A month in which nothing was sold has zero. */
    public List<Month> months() {
        return period.months().stream()
                .map(month -> new Month(month, byMonth.getOrDefault(month, ZERO)))
                .toList();
    }

    public Money otherCustomers() {
        return net.minus(customers.stream().map(Customer::net).reduce(ZERO, Money::plus));
    }

    public Money otherProducts() {
        return net.minus(services)
                .minus(products.stream().map(Product::net).reduce(ZERO, Money::plus));
    }
}
