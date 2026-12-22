package erp.reports.domain;

import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import java.util.List;
import java.util.UUID;

/** What the goods in the warehouse are worth at the current cost from the catalog. An estimate. */
public record StockValue(List<Category> categories) {

    public record Category(UUID id, String name, long products, long pieces, Money value) {}

    public long products() {
        return categories.stream().mapToLong(Category::products).sum();
    }

    public long pieces() {
        return categories.stream().mapToLong(Category::pieces).sum();
    }

    public Money value() {
        return categories.stream()
                .map(Category::value)
                .reduce(Money.zero(Currency.PLN), Money::plus);
    }
}
