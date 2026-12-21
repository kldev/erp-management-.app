package erp.inventory.adapter.db;

import erp.inventory.DocumentStock;
import erp.shared.domain.Uuid7;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class DbDocumentStock implements DocumentStock {

    private final ProductStockView products;
    private final JdbcClient db;

    DbDocumentStock(ProductStockView products, @Qualifier("writeJdbc") JdbcClient db) {
        this.products = products;
        this.db = db;
    }

    @Override
    public Map<UUID, Integer> quantities(Collection<UUID> productIds) {
        return products.findByProductIdIn(productIds).stream()
                .collect(Collectors.toUnmodifiableMap(row -> row.productId, row -> row.quantity));
    }

    @Override
    public void issue(Document document, List<Line> lines) {
        move("call app.stock_issue(?, ?, ?, ?, ?, ?)", document, lines);
    }

    @Override
    public void takeBack(Document document, List<Line> lines) {
        move("call app.stock_return(?, ?, ?, ?, ?, ?)", document, lines);
    }

    private void move(String call, Document document, List<Line> lines) {
        db.sql(call)
                .params(
                        code(document.type()),
                        document.id(),
                        document.number(),
                        lines.stream().map(_ -> Uuid7.create()).toArray(UUID[]::new),
                        lines.stream().map(Line::productId).toArray(UUID[]::new),
                        lines.stream().map(Line::quantity).toArray(Integer[]::new))
                .update();
    }

    private static String code(DocumentType type) {
        return switch (type) {
            case ORDER -> "order";
        };
    }
}
