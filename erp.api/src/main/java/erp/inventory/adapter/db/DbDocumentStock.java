package erp.inventory.adapter.db;

import erp.inventory.DocumentStock;
import erp.inventory.NotEnoughStockException;
import erp.inventory.NotEnoughStockException.Shortage;
import erp.inventory.domain.StockErrors;
import erp.shared.domain.Uuid7;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class DbDocumentStock implements DocumentStock {

    static final String NOT_ENOUGH = "ER003";

    private static final JsonMapper JSON = JsonMapper.shared();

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
        try {
            move("call app.stock_issue(?, ?, ?, ?, ?, ?)", document, lines);
        } catch (DataAccessException e) {
            throw notEnough(e).orElseThrow(() -> e);
        }
    }

    @Override
    public void receive(Document document, List<Line> lines) {
        move("call app.stock_receive(?, ?, ?, ?, ?, ?)", document, lines);
    }

    @Override
    public void takeBack(Document document, List<Line> lines) {
        move("call app.stock_return(?, ?, ?, ?, ?, ?)", document, lines);
    }

    /** The procedure lists the missing products in the detail of its error. */
    private static Optional<RuntimeException> notEnough(DataAccessException e) {
        return e.getMostSpecificCause() instanceof PSQLException cause
                        && NOT_ENOUGH.equals(cause.getSQLState())
                        && cause.getServerErrorMessage() != null
                        && cause.getServerErrorMessage().getDetail() != null
                ? Optional.of(
                        new NotEnoughStockException(
                                StockErrors.NOT_ENOUGH,
                                List.of(
                                        JSON.readValue(
                                                cause.getServerErrorMessage().getDetail(),
                                                Shortage[].class)),
                                e))
                : Optional.empty();
    }

    private void move(String call, Document document, List<Line> lines) {
        db.sql(call)
                .params(
                        document.type().code(),
                        document.id(),
                        document.number(),
                        lines.stream().map(_ -> Uuid7.create()).toArray(UUID[]::new),
                        lines.stream().map(Line::productId).toArray(UUID[]::new),
                        lines.stream().map(Line::quantity).toArray(Integer[]::new))
                .update();
    }
}
