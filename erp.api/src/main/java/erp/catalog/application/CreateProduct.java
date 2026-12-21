package erp.catalog.application;

import erp.catalog.domain.Product;
import erp.catalog.domain.ProductDetails;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class CreateProduct {

    private final Products products;
    private final CategoryChoice categoryChoice;
    private final WriteSession writeSession;

    CreateProduct(Products products, CategoryChoice categoryChoice, WriteSession writeSession) {
        this.products = products;
        this.categoryChoice = categoryChoice;
        this.writeSession = writeSession;
    }

    /** Returns the identifier of the new product. Its version is 1. */
    public Result<UUID> handle(ProductDetails.Input input) {
        var checks = new Checks();
        var details = ProductDetails.check(checks, input);
        if (checks.failed()) {
            return checks.refused();
        }
        var decision =
                categoryChoice.decide(
                        details.categoryId(),
                        category -> Product.create(Uuid7.create(), details, category));
        return switch (decision) {
            case Result.Refused<Product>(var refusal) -> Result.refused(refusal);
            case Result.Ok<Product>(var product) ->
                    Result.ok(
                            writeSession.execute(() -> {
                                products.create(product);
                                return product.id();
                            }));
        };
    }
}
