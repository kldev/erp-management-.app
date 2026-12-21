package erp.catalog.application;

import erp.catalog.domain.ProductDetails;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeProduct {

    private final Products products;
    private final CategoryChoice categoryChoice;
    private final AggregateChange change;

    ChangeProduct(Products products, CategoryChoice categoryChoice, AggregateChange change) {
        this.products = products;
        this.categoryChoice = categoryChoice;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, ProductDetails.Input input) {
        var checks = new Checks();
        checks.required("version", version);
        var details = ProductDetails.check(checks, input);
        return change.apply(
                checks,
                () -> products.find(id),
                product ->
                        categoryChoice.decide(
                                details.categoryId(),
                                category -> product.change(details, category)),
                product -> products.saveDetails(product, version));
    }
}
