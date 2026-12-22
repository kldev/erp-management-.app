package erp.purchasing.application;

import erp.inventory.DocumentStock;
import erp.inventory.DocumentStock.Document;
import erp.inventory.DocumentStock.DocumentType;
import erp.inventory.DocumentStock.Line;
import erp.purchasing.domain.PurchaseOrder;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Closes the purchase and adds all its goods to the stock, both or neither. */
@Service
public class ReceivePurchaseOrder {

    private final PurchaseOrders purchases;
    private final DocumentStock stock;
    private final AggregateChange change;

    ReceivePurchaseOrder(PurchaseOrders purchases, DocumentStock stock, AggregateChange change) {
        this.purchases = purchases;
        this.stock = stock;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> purchases.find(id),
                PurchaseOrder::receive,
                purchase -> {
                    // The version first: a refused one must not touch the stock.
                    var newVersion = purchases.saveReceived(purchase, version);
                    stock.receive(
                            new Document(
                                    DocumentType.PURCHASE_ORDER, purchase.id(), purchase.number()),
                            purchase.lines().stream()
                                    .map(line -> new Line(line.productId(), line.quantity()))
                                    .toList());
                    return newVersion;
                });
    }
}
