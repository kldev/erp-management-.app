package erp.purchasing.application;

import erp.catalog.CatalogProducts;
import erp.purchasing.domain.PurchaseOrderLineDraft;
import erp.purchasing.domain.PurchasedProduct;
import erp.purchasing.domain.Supplier;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Finds what a request points at, before the domain decides whether it may be bought. */
@Component
class PurchaseReferences {

    private final Suppliers suppliers;
    private final CatalogProducts catalog;

    PurchaseReferences(Suppliers suppliers, CatalogProducts catalog) {
        this.suppliers = suppliers;
        this.catalog = catalog;
    }

    /** Adds an error when it is unknown. A missing id already has its error. */
    Optional<Supplier> findSupplier(Checks checks, UUID id) {
        if (id == null) {
            return Optional.empty();
        }
        var supplier = suppliers.find(id);
        if (supplier.isEmpty()) {
            checks.add("supplierId", GeneralErrors.UNKNOWN_REFERENCE);
        }
        return supplier;
    }

    /** Adds an error for each unknown product. Complete only when no check failed. */
    Map<UUID, PurchasedProduct> findProducts(Checks checks, List<PurchaseOrderLineDraft> lines) {
        var ids =
                lines.stream()
                        .map(PurchaseOrderLineDraft::productId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
        var products =
                catalog.find(ids).stream()
                        .map(product ->
                                new PurchasedProduct(
                                        product.id(),
                                        product.sku(),
                                        product.name(),
                                        product.vatCategory(),
                                        product.active()))
                        .collect(Collectors.toMap(PurchasedProduct::id, Function.identity()));
        PurchaseOrderLineDraft.checkProductsExist(checks, lines, products.keySet());
        return products;
    }
}
