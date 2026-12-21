package erp.inventory;

import erp.shared.application.RefusedException;
import erp.shared.domain.Refusal;
import java.util.List;
import java.util.UUID;

/** Says which products of a document are missing, all of them at once. */
public class NotEnoughStockException extends RefusedException {

    /** The available pieces are the ones from the moment of the refusal. */
    public record Shortage(UUID productId, int requested, int available) {}

    private final transient List<Shortage> shortages;

    public NotEnoughStockException(Refusal refusal, List<Shortage> shortages, Throwable cause) {
        super(refusal, cause);
        this.shortages = List.copyOf(shortages);
    }

    public List<Shortage> shortages() {
        return shortages;
    }
}
