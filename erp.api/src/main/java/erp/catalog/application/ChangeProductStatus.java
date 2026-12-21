package erp.catalog.application;

import erp.catalog.domain.Product;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;

@Service
public class ChangeProductStatus {

    private final Products products;
    private final AggregateChange change;

    ChangeProductStatus(Products products, AggregateChange change) {
        this.products = products;
        this.change = change;
    }

    public Result<Long> activate(UUID id, Long version) {
        return apply(id, version, Product::activate);
    }

    public Result<Long> deactivate(UUID id, Long version) {
        return apply(id, version, Product::deactivate);
    }

    private Result<Long> apply(UUID id, Long version, Function<Product, Result<Product>> decision) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> products.find(id),
                decision,
                product -> products.saveStatus(product, version));
    }
}
