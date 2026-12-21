package erp.catalog.adapter.db;

import erp.catalog.CatalogProducts;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class DbCatalogProducts implements CatalogProducts {

    private final ProductListView rows;

    DbCatalogProducts(ProductListView rows) {
        this.rows = rows;
    }

    @Override
    public List<CatalogProduct> find(Collection<UUID> ids) {
        return rows.findByIdIn(ids).stream().map(DbCatalogProducts::toProduct).toList();
    }

    private static CatalogProduct toProduct(ProductListRow row) {
        return new CatalogProduct(
                row.id,
                row.sku,
                row.name,
                new Money(row.price, Currency.valueOf(row.priceCurrency)),
                VatCategory.of(row.vatCategory).orElseThrow(),
                row.active);
    }
}
