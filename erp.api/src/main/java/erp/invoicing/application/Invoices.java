package erp.invoicing.application;

import erp.invoicing.domain.Buyer;
import erp.invoicing.domain.ExportEvidence;
import erp.invoicing.domain.Invoice;
import erp.invoicing.domain.InvoiceEvidence;
import erp.invoicing.domain.InvoiceStatus;
import erp.shared.application.Chunk;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port. Methods that change data need an open write session. The ones with a version return the new
 * one.
 */
public interface Invoices {

    /**
     * A null field means no filter. The text is a part of the number of the invoice or its order,
     * or of the buyer's name.
     */
    record Filter(
            String text,
            InvoiceStatus status,
            Boolean overdue,
            Boolean evidenceMissing,
            UUID customerId) {}

    /** An invoice on a list, without its lines. The order may be missing, see {@link Invoice}. */
    record Summary(
            UUID id,
            String number,
            UUID orderId,
            String orderNumber,
            UUID customerId,
            String buyerName,
            InvoiceStatus status,
            boolean overdue,
            LocalDate issueDate,
            LocalDate dueDate,
            Money grossTotal) {}

    /**
     * An invoice with everything a person sees on its card. The buyer of a draft is the current
     * customer. Moves that have not happened are null.
     */
    record Shown(
            Invoice invoice,
            String orderNumber,
            Buyer buyer,
            boolean overdue,
            Instant createdAt,
            String createdByName,
            Instant paidAt,
            Instant cancelledAt,
            List<ShownEvidence> evidence) {}

    record ShownEvidence(ExportEvidence evidence, Instant addedAt, String addedByName) {}

    /** The buyer is the current customer. */
    record DraftAbroad(CountryCode deliveryCountry, Buyer buyer) {}

    /** What the database adds to an invoice when it is sent. */
    record Numbered(String number, long version) {}

    Optional<Invoice> find(UUID id);

    Optional<InvoiceEvidence> findWithEvidence(UUID id);

    Optional<Shown> show(UUID id);

    /** From the newest one. */
    Chunk<Summary> list(Filter filter, int page, int size);

    /** Drafts for goods delivered outside Poland, from the oldest one. */
    List<DraftAbroad> draftsAbroad();

    /** Also a draft is active, only a cancelled invoice is not. */
    boolean hasActiveFor(UUID orderId);

    void create(Invoice invoice);

    long saveDraft(Invoice invoice, long expectedVersion);

    Numbered saveSent(Invoice invoice, long expectedVersion);

    long savePaid(Invoice invoice, long expectedVersion);

    long saveCancelled(Invoice invoice, long expectedVersion);

    long addEvidence(UUID invoiceId, ExportEvidence evidence, long expectedVersion);

    long removeEvidence(UUID invoiceId, UUID evidenceId, long expectedVersion);

    void delete(Invoice invoice, long expectedVersion);
}
