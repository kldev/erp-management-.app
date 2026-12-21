package erp.sales.application;

import erp.inventory.DocumentStock.Document;
import erp.inventory.DocumentStock.DocumentType;
import erp.inventory.DocumentStock.Line;
import erp.sales.domain.OrderLine;
import java.util.List;
import java.util.UUID;

/** An order the way the stock sees it. The same goods leave and come back. */
final class OrderStock {

    private OrderStock() {}

    static Document document(UUID id, String number) {
        return new Document(DocumentType.ORDER, id, number);
    }

    static List<Line> lines(List<OrderLine> lines) {
        return lines.stream().map(line -> new Line(line.productId(), line.quantity())).toList();
    }
}
