package erp.catalog.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

public final class CatalogErrors {

    public static final Refusal CATEGORY_NAME_TAKEN =
            Refusal.of("category.name_taken", RefusalKind.CONFLICT);
    public static final Refusal SKU_TAKEN = Refusal.of("product.sku_taken", RefusalKind.CONFLICT);
    public static final Refusal CATEGORY_INACTIVE =
            Refusal.of("product.category_inactive", RefusalKind.CONFLICT);

    private CatalogErrors() {}
}
