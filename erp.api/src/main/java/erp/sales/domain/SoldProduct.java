package erp.sales.domain;

import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.util.UUID;

/** What an order needs to know about a product. The price is net, for one piece. */
public record SoldProduct(
        UUID id, String sku, String name, Money price, VatCategory vatCategory, boolean active) {}
