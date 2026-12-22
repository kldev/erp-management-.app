package erp.sales.domain;

import erp.shared.domain.ExchangeRate;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.util.Optional;
import java.util.UUID;

/**
 * What an order needs to know about a product. The price is net, for one piece, and in PLN as in
 * the catalog, until it is converted.
 */
public record SoldProduct(
        UUID id, String sku, String name, Money price, VatCategory vatCategory, boolean active) {

    /** The price is rounded here, before the quantity and the discount. Without a rate it stays. */
    public SoldProduct pricedAt(Optional<ExchangeRate> rate) {
        return rate.map(known ->
                        new SoldProduct(id, sku, name, known.fromPln(price), vatCategory, active))
                .orElse(this);
    }
}
