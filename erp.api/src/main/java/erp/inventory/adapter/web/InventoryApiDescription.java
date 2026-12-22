package erp.inventory.adapter.web;

import static erp.shared.adapter.web.ApiDescription.addCodes;
import static erp.shared.adapter.web.ApiDescription.nullableReference;
import static erp.shared.adapter.web.ApiDescription.property;
import static erp.shared.adapter.web.ApiDescription.reference;

import erp.inventory.DocumentStock.DocumentType;
import erp.inventory.domain.MovementType;
import erp.inventory.domain.StockErrors;
import erp.shared.adapter.web.RefusalCodes;
import java.util.Arrays;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which texts are codes. */
@Configuration
class InventoryApiDescription {

    @Bean
    RefusalCodes inventoryRefusalCodes() {
        return RefusalCodes.of(StockErrors.class);
    }

    @Bean
    OpenApiCustomizer describeInventory() {
        return api -> {
            addCodes(
                    api,
                    "MovementType",
                    Arrays.stream(MovementType.values()).map(MovementType::code).toList());
            property(api, "StockMovementResponse", "type", reference("MovementType"));
            addCodes(
                    api,
                    "DocumentType",
                    Arrays.stream(DocumentType.values()).map(DocumentType::code).toList());
            property(api, "MovementDocumentResponse", "type", reference("DocumentType"));
            property(
                    api,
                    "StockMovementResponse",
                    "document",
                    nullableReference("MovementDocumentResponse"));
        };
    }
}
