package erp.purchasing.domain;

import erp.shared.domain.VatCategory;
import java.util.UUID;

/** What a purchase needs to know about a product. The cost is not here, a person gives it. */
public record PurchasedProduct(
        UUID id, String sku, String name, VatCategory vatCategory, boolean active) {}
