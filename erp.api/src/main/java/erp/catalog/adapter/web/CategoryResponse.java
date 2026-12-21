package erp.catalog.adapter.web;

import erp.catalog.domain.Category;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

record CategoryResponse(
        @Schema(description = "Identifier") UUID id,
        @Schema(description = "Unique regardless of case") String name,
        @Schema(description = "Only an active category can be given to a product") boolean active,
        @Schema(description = "Send it back with a change") long version) {

    static CategoryResponse of(Category category) {
        return new CategoryResponse(
                category.id(), category.name(), category.active(), category.version());
    }
}
