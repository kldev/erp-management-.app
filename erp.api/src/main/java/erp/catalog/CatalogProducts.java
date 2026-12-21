package erp.catalog;

import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Products as documents of other modules see them. */
public interface CatalogProducts {

    /** The price is net, for one piece. Only an active product may be in a new document. */
    record CatalogProduct(
            UUID id,
            String sku,
            String name,
            Money price,
            VatCategory vatCategory,
            boolean active) {}

    /** Unknown products are simply not in the result. */
    List<CatalogProduct> find(Collection<UUID> ids);
}
