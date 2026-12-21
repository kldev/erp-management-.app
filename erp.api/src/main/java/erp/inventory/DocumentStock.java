package erp.inventory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The stock as documents of other modules see it. Methods that change it need an open write
 * session, so the goods move together with the document or not at all.
 */
public interface DocumentStock {

    enum DocumentType {
        ORDER
    }

    /** The document that causes the movement. */
    record Document(DocumentType type, UUID id, String number) {}

    /** A product may be in a document only once. */
    record Line(UUID productId, int quantity) {}

    /** Pieces of each known product, also of one that never had any. */
    Map<UUID, Integer> quantities(Collection<UUID> productIds);

    /**
     * Refused as a whole when any of the products is missing.
     *
     * @throws NotEnoughStockException with all the missing products
     */
    void issue(Document document, List<Line> lines);

    /** Gives back what the document has taken. The second time is a bug in the caller. */
    void takeBack(Document document, List<Line> lines);
}
