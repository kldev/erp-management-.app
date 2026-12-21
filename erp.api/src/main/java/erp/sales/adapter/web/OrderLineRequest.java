package erp.sales.adapter.web;

import erp.sales.domain.OrderLineDraft;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

/** There is no price, because it always comes from the catalog. */
record OrderLineRequest(
        @Schema(description = "Product, at most once in an order") UUID productId,
        @Schema(description = "Whole pieces", minimum = "1", maximum = "1000000") Integer quantity,
        @Schema(
                        description =
                                "Percent from 0 to 100 with at most two decimal places. Empty means no discount",
                        example = "10")
                String discount) {

    /** A missing list or line becomes an error of its field. */
    static List<OrderLineDraft.Input> toInput(List<OrderLineRequest> lines) {
        return lines == null
                ? null
                : lines.stream()
                        .map(line ->
                                line == null
                                        ? new OrderLineDraft.Input(null, null, null)
                                        : new OrderLineDraft.Input(
                                                line.productId, line.quantity, line.discount))
                        .toList();
    }
}
