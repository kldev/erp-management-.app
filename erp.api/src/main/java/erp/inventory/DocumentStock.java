package erp.inventory;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The stock as documents of other modules see it. Methods that change it need an open write
 * session, so the goods move together with the document or not at all.
 */
public interface DocumentStock {

    /** The database has the same list in a constraint. */
    enum DocumentType {
        ORDER("order"),
        PURCHASE_ORDER("purchase_order");

        private final String code;

        DocumentType(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }

        public static Optional<DocumentType> of(String code) {
            return Arrays.stream(values()).filter(type -> type.code.equals(code)).findFirst();
        }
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

    /** Adds bought goods, also of a product that never had any. The second time is a bug. */
    void receive(Document document, List<Line> lines);

    /** Gives back what the document has taken. The second time is a bug in the caller. */
    void takeBack(Document document, List<Line> lines);
}
