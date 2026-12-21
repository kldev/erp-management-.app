package erp.catalog.adapter.db;

import erp.catalog.application.Products;
import erp.catalog.domain.Product;
import erp.catalog.domain.ProductDetails;
import erp.shared.application.Chunk;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Reads from a view through JPA, writes with procedures through JDBC. */
@Component
class DbProducts implements Products {

    private final ProductListView rows;
    private final JdbcClient db;

    DbProducts(ProductListView rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
    }

    @Override
    public Optional<Product> find(UUID id) {
        return rows.findById(id).map(DbProducts::toDomain);
    }

    @Override
    public Optional<Shown> show(UUID id) {
        return rows.findById(id).map(DbProducts::toShown);
    }

    @Override
    @Transactional(readOnly = true)
    public Chunk<Shown> list(Filter filter, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by("name", "id"));
        var slice = rows.findBy(ProductListView.matching(filter), query -> query.slice(pageable));
        return new Chunk<>(
                slice.getContent().stream().map(DbProducts::toShown).toList(), slice.hasNext());
    }

    @Override
    public void create(Product product) {
        var details = product.details();
        db.sql("call app.product_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(
                        product.id(),
                        details.sku(),
                        details.name(),
                        details.description(),
                        details.categoryId(),
                        details.price().amount(),
                        details.price().currency().name(),
                        details.cost().amount(),
                        details.cost().currency().name(),
                        details.vatCategory().code(),
                        details.lowStockThreshold())
                .update();
    }

    @Override
    public long saveDetails(Product product, long expectedVersion) {
        var details = product.details();
        return newVersion(
                "call app.product_change(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                product.id(),
                expectedVersion,
                details.sku(),
                details.name(),
                details.description(),
                details.categoryId(),
                details.price().amount(),
                details.price().currency().name(),
                details.cost().amount(),
                details.cost().currency().name(),
                details.vatCategory().code(),
                details.lowStockThreshold());
    }

    @Override
    public long saveStatus(Product product, long expectedVersion) {
        return newVersion(
                "call app.product_set_active(?, ?, ?)",
                product.id(),
                expectedVersion,
                product.active());
    }

    /** Procedures take the expected version and give back the new one in the same parameter. */
    private long newVersion(String call, Object... parameters) {
        return db.sql(call).params(parameters).query(Long.class).single();
    }

    private static Shown toShown(ProductListRow row) {
        return new Shown(
                toDomain(row), row.categoryName, row.categoryActive, row.stock, row.lowStock);
    }

    private static Product toDomain(ProductListRow row) {
        var details =
                new ProductDetails(
                        row.sku,
                        row.name,
                        row.description,
                        row.categoryId,
                        money(row.price, row.priceCurrency),
                        money(row.cost, row.costCurrency),
                        VatCategory.of(row.vatCategory).orElseThrow(),
                        row.lowStockThreshold);
        return new Product(row.id, details, row.active, row.version);
    }

    private static Money money(BigDecimal amount, String currency) {
        return new Money(amount, Currency.valueOf(currency));
    }
}
