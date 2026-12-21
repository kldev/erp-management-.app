package erp.sales.application;

import erp.catalog.CatalogProducts;
import erp.sales.domain.OrderLineDraft;
import erp.sales.domain.SoldProduct;
import erp.shared.domain.Checks;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Finds the products chosen in a request, before the domain decides whether they may be sold. */
@Component
class OrderProducts {

    private final CatalogProducts catalog;

    OrderProducts(CatalogProducts catalog) {
        this.catalog = catalog;
    }

    /** Adds an error for each unknown product. Complete only when no check failed. */
    Map<UUID, SoldProduct> find(Checks checks, List<OrderLineDraft> lines) {
        var ids =
                lines.stream()
                        .map(OrderLineDraft::productId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
        var products =
                catalog.find(ids).stream()
                        .map(product ->
                                new SoldProduct(
                                        product.id(),
                                        product.sku(),
                                        product.name(),
                                        product.price(),
                                        product.vatCategory(),
                                        product.active()))
                        .collect(Collectors.toMap(SoldProduct::id, Function.identity()));
        OrderLineDraft.checkProductsExist(checks, lines, products.keySet());
        return products;
    }
}
