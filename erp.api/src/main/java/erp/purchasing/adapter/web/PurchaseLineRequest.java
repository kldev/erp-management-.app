package erp.purchasing.adapter.web;

import erp.purchasing.domain.PurchaseOrderLineDraft;
import erp.shared.adapter.web.MoneyBody;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

record PurchaseLineRequest(
        @Schema(description = "Product, at most once in a purchase") UUID productId,
        @Schema(description = "Whole pieces", minimum = "1", maximum = "1000000") Integer quantity,
        @Schema(
                        description =
                                "Net price of one piece from the supplier, from 0 to 9999999.99. The cost in the catalog is only a hint")
                MoneyBody unitCost) {

    /** A missing list or line becomes an error of its field. */
    static List<PurchaseOrderLineDraft.Input> toInput(List<PurchaseLineRequest> lines) {
        return lines == null
                ? null
                : lines.stream()
                        .map(line ->
                                line == null
                                        ? new PurchaseOrderLineDraft.Input(null, null, null)
                                        : new PurchaseOrderLineDraft.Input(
                                                line.productId,
                                                line.quantity,
                                                MoneyBody.toInput(line.unitCost)))
                        .toList();
    }
}
