package erp.inventory;

import erp.testing.DatabaseSupport;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Gatherer;

/**
 * Follows the movements of a product one by one. SQL can compare their sum with the stock, and this
 * tells where it went wrong.
 */
public final class MovementHistory {

    public record Movement(int change, int quantityAfter) {}

    private MovementHistory() {}

    public static List<Movement> of(UUID product) {
        return DatabaseSupport.ADMIN
                .sql(
                        "select change, quantity_after from app.stock_movements"
                                + " where product_id = ? order by position")
                .param(product)
                .query(Movement.class)
                .list();
    }

    public static Optional<Movement> firstMismatch(List<Movement> movements) {
        return movements.stream().gather(mismatch()).findFirst();
    }

    /** Lets through only the first movement whose stock is not the sum so far, and stops there. */
    private static Gatherer<Movement, ?, Movement> mismatch() {
        return Gatherer.<Movement, int[], Movement>ofSequential(
                () -> new int[1],
                (sum, movement, found) -> {
                    sum[0] += movement.change();
                    return sum[0] == movement.quantityAfter() || (found.push(movement) && false);
                });
    }
}
