package erp.purchasing.domain;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import erp.shared.domain.Refusal;
import erp.shared.domain.Result;
import erp.shared.domain.Versioned;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Only a draft changes its content, and there is no way back to a draft. The author is the person
 * who changed the content last. The database gives the number. Submitting in EUR fixes the exchange
 * rate, otherwise it is null.
 */
public record PurchaseOrder(
        UUID id,
        String number,
        UUID supplierId,
        PurchaseOrderStatus status,
        UUID authorId,
        ExchangeRate exchangeRate,
        List<PurchaseOrderLine> lines,
        long version)
        implements Versioned {

    public PurchaseOrder {
        lines = List.copyOf(lines);
    }

    /** The supplier and all the products of the draft are known. */
    public static Result<PurchaseOrder> create(
            UUID id,
            UUID author,
            PurchaseOrderDraft draft,
            Supplier supplier,
            Map<UUID, PurchasedProduct> products) {
        return withContent(id, null, author, draft, supplier, products, 1);
    }

    /**
     * Whoever changes the content becomes the author, so nobody can write a large amount into the
     * draft of another person and approve it alone. The same content changes nothing, also when the
     * supplier or a product has become inactive or has a new name.
     */
    public Result<PurchaseOrder> change(
            UUID person,
            PurchaseOrderDraft draft,
            Supplier supplier,
            Map<UUID, PurchasedProduct> products) {
        if (status != PurchaseOrderStatus.DRAFT) {
            return Result.refused(PurchaseOrderErrors.NOT_DRAFT);
        }
        if (draft.equals(content())) {
            return Result.ok(this);
        }
        return withContent(id, number, person, draft, supplier, products, version);
    }

    /**
     * The author stays, whoever submits it. A missing rate is the last thing to refuse, because
     * nobody can do anything about it but wait.
     */
    public Result<PurchaseOrder> submit(
            Supplier supplier, Map<UUID, PurchasedProduct> products, Optional<ExchangeRate> rate) {
        return switch (status) {
            case SUBMITTED -> Result.ok(this);
            case DRAFT ->
                    inactive(content(), supplier, products)
                            .or(() -> missing(rate))
                            .<Result<PurchaseOrder>>map(Result::refused)
                            .orElseGet(() ->
                                    Result.ok(
                                            with(
                                                    PurchaseOrderStatus.SUBMITTED,
                                                    rate.orElse(null))));
            case APPROVED, RECEIVED, CANCELLED -> Result.refused(PurchaseOrderErrors.NOT_DRAFT);
        };
    }

    /**
     * The role does not matter, so an administrator has no exception. The amount is counted at the
     * rate of the submission, so a later one changes nothing.
     */
    public Result<PurchaseOrder> approve(UUID approver, Money authorLimit) {
        return switch (status) {
            case APPROVED -> Result.ok(this);
            case SUBMITTED ->
                    approver.equals(authorId)
                                    && needsAnotherPerson(
                                            inPln(netTotal(), exchangeRate).orElseThrow(),
                                            authorLimit)
                            ? Result.refused(PurchaseOrderErrors.AUTHOR_CANNOT_APPROVE)
                            : Result.ok(with(PurchaseOrderStatus.APPROVED));
            case DRAFT, RECEIVED, CANCELLED -> Result.refused(PurchaseOrderErrors.NOT_SUBMITTED);
        };
    }

    /** All the goods at once. The cost in the catalog stays as it was. */
    public Result<PurchaseOrder> receive() {
        return switch (status) {
            case RECEIVED -> Result.ok(this);
            case APPROVED -> Result.ok(with(PurchaseOrderStatus.RECEIVED));
            case DRAFT, SUBMITTED, CANCELLED -> Result.refused(PurchaseOrderErrors.NOT_APPROVED);
        };
    }

    public Result<PurchaseOrder> cancel() {
        return switch (status) {
            case CANCELLED -> Result.ok(this);
            case DRAFT, SUBMITTED, APPROVED -> Result.ok(with(PurchaseOrderStatus.CANCELLED));
            case RECEIVED -> Result.refused(PurchaseOrderErrors.ALREADY_RECEIVED);
        };
    }

    /** Only a draft may disappear, because nobody has relied on it yet. */
    public Result<PurchaseOrder> delete() {
        return status == PurchaseOrderStatus.DRAFT
                ? Result.ok(this)
                : Result.refused(PurchaseOrderErrors.NOT_DRAFT);
    }

    public Money netTotal() {
        return PurchaseOrderLine.total(lines);
    }

    public Currency currency() {
        return netTotal().currency();
    }

    /** Empty when an amount in EUR has no rate, which is null then. */
    public static Optional<Money> inPln(Money amount, ExchangeRate rate) {
        if (amount.currency() == Currency.PLN) {
            return Optional.of(amount);
        }
        return Optional.ofNullable(rate).map(known -> known.toPln(amount));
    }

    /**
     * From this total on, the author may not approve. Both are in PLN. A screen asks the same
     * before saving.
     */
    public static boolean needsAnotherPerson(Money netTotal, Money authorLimit) {
        return netTotal.isAtLeast(authorLimit);
    }

    private Optional<Refusal> missing(Optional<ExchangeRate> rate) {
        return currency() == Currency.PLN || rate.isPresent()
                ? Optional.empty()
                : Optional.of(GeneralErrors.EXCHANGE_RATE_MISSING);
    }

    private PurchaseOrderDraft content() {
        return new PurchaseOrderDraft(
                supplierId, lines.stream().map(PurchaseOrderLine::draft).toList());
    }

    private static Result<PurchaseOrder> withContent(
            UUID id,
            String number,
            UUID author,
            PurchaseOrderDraft draft,
            Supplier supplier,
            Map<UUID, PurchasedProduct> products,
            long version) {
        return inactive(draft, supplier, products)
                .<Result<PurchaseOrder>>map(Result::refused)
                .orElseGet(() ->
                        Result.ok(
                                new PurchaseOrder(
                                        id,
                                        number,
                                        draft.supplierId(),
                                        PurchaseOrderStatus.DRAFT,
                                        author,
                                        null,
                                        PurchaseOrderLine.of(draft.lines(), products),
                                        version)));
    }

    /** Why this content may not be bought now, or empty. */
    private static Optional<Refusal> inactive(
            PurchaseOrderDraft draft, Supplier supplier, Map<UUID, PurchasedProduct> products) {
        if (!supplier.active()) {
            return Optional.of(PurchaseOrderErrors.SUPPLIER_INACTIVE);
        }
        return draft.lines().stream().allMatch(line -> products.get(line.productId()).active())
                ? Optional.empty()
                : Optional.of(PurchaseOrderErrors.PRODUCT_INACTIVE);
    }

    private PurchaseOrder with(PurchaseOrderStatus newStatus) {
        return with(newStatus, exchangeRate);
    }

    private PurchaseOrder with(PurchaseOrderStatus newStatus, ExchangeRate rate) {
        return new PurchaseOrder(id, number, supplierId, newStatus, authorId, rate, lines, version);
    }
}
