package erp.purchasing.application;

import erp.purchasing.domain.PurchaseOrder;
import erp.purchasing.domain.PurchaseOrderLine;
import erp.purchasing.domain.PurchaseOrderStatus;
import erp.shared.application.Chunk;
import erp.shared.domain.Money;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port. Methods that change data need an open write session. The ones with a version return the new
 * one.
 */
public interface PurchaseOrders {

    /** A null field means no filter. The text is a part of the number or of the supplier's name. */
    record Filter(String text, PurchaseOrderStatus status, UUID supplierId) {}

    /** A purchase on a list, without its lines. The name of the supplier is the current one. */
    record Summary(
            UUID id,
            String number,
            Instant createdAt,
            UUID supplierId,
            String supplierName,
            PurchaseOrderStatus status,
            Money netTotal) {}

    /** Whether the product is active is the only thing that is not a copy. */
    record ShownLine(PurchaseOrderLine line, boolean productActive) {}

    /** Who did something and when. */
    record Move(String personName, Instant at) {}

    /** Everything a person sees on the card. Moves that have not happened are null. */
    record Shown(
            PurchaseOrder purchase,
            List<ShownLine> lines,
            String supplierName,
            String authorName,
            Instant createdAt,
            Instant submittedAt,
            Move approval,
            Move receipt,
            Instant cancelledAt) {}

    /** What the first request with a key asked for and got. */
    record FirstRequest(UUID id, String number, String digest) {}

    Optional<PurchaseOrder> find(UUID id);

    Optional<Shown> show(UUID id);

    /** From the newest one. */
    Chunk<Summary> list(Filter filter, int page, int size);

    /** Only of the current actor. Nobody finds a purchase of others. */
    Optional<FirstRequest> findByRequestKey(UUID requestKey);

    /**
     * The current actor becomes the author. Returns the number. Refused when the actor has already
     * used the key.
     */
    String create(PurchaseOrder purchase, UUID requestKey, String requestDigest);

    /** Replaces the supplier and all lines, and the current actor becomes the author. */
    long saveContent(PurchaseOrder purchase, long expectedVersion);

    long saveSubmitted(PurchaseOrder purchase, long expectedVersion);

    /** Approved by the current actor. */
    long saveApproved(PurchaseOrder purchase, long expectedVersion);

    /** Received by the current actor. */
    long saveReceived(PurchaseOrder purchase, long expectedVersion);

    long saveCancelled(PurchaseOrder purchase, long expectedVersion);

    void delete(PurchaseOrder purchase, long expectedVersion);
}
