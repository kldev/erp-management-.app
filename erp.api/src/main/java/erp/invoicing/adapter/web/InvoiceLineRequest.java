package erp.invoicing.adapter.web;

import erp.invoicing.domain.InvoiceItem;
import erp.shared.adapter.web.MoneyBody;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

record InvoiceLineRequest(
        @Schema(description = "What is sold, e.g. a service", maxLength = InvoiceItem.MAX_NAME)
                String name,
        @Schema(description = "Kind of the VAT rate") String vatCategory,
        @Schema(description = "Whole pieces", minimum = "1", maximum = "1000000") Integer quantity,
        @Schema(description = "Net price of one piece, from 0 to 9999999.99") MoneyBody unitPrice) {

    /** A missing list or line becomes an error of its field. */
    static List<InvoiceItem.Input> toInput(List<InvoiceLineRequest> lines) {
        return lines == null
                ? null
                : lines.stream()
                        .map(line ->
                                line == null
                                        ? new InvoiceItem.Input(null, null, null, null)
                                        : new InvoiceItem.Input(
                                                line.name,
                                                line.vatCategory,
                                                line.quantity,
                                                MoneyBody.toInput(line.unitPrice)))
                        .toList();
    }
}
