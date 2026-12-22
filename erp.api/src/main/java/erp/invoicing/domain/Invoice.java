package erp.invoicing.domain;

import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import erp.shared.domain.TaxBasis;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
import erp.shared.domain.VatNumberStatus;
import erp.shared.domain.Versioned;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A draft may change and has no number, issue date or buyer. Sending gives it all three, and in EUR
 * also an exchange rate, and from then on only the status changes. Without an order the order id is
 * null.
 */
public record Invoice(
        UUID id,
        String number,
        UUID orderId,
        UUID customerId,
        InvoiceStatus status,
        CountryCode deliveryCountry,
        LocalDate issueDate,
        LocalDate dueDate,
        Buyer buyer,
        ExchangeRate exchangeRate,
        List<InvoiceLine> lines,
        long version)
        implements Versioned {

    public Invoice {
        lines = List.copyOf(lines);
    }

    /**
     * Takes all lines of the order as they are. Its customer may be inactive, because the goods
     * have already been ordered.
     */
    public static Result<Invoice> fromOrder(
            UUID id,
            OrderToInvoice order,
            boolean alreadyInvoiced,
            LocalDate dueDate,
            TaxedSale sale,
            Map<VatCategory, TaxDecision> taxes) {
        if (order.cancelled()) {
            return Result.refused(InvoiceErrors.ORDER_CANCELLED);
        }
        if (alreadyInvoiced) {
            return Result.refused(InvoiceErrors.ORDER_ALREADY_INVOICED);
        }
        if (!sale.hasRules()) {
            return Result.refused(InvoiceErrors.COUNTRY_NOT_SUPPORTED);
        }
        return Result.ok(
                draft(
                        id,
                        order.id(),
                        order.customerId(),
                        order.deliveryCountry(),
                        dueDate,
                        InvoiceLine.of(order.items(), taxes),
                        1));
    }

    /** For example for a service. For now everything is sold in Poland. */
    public static Result<Invoice> withoutOrder(
            UUID id,
            InvoiceDraft draft,
            boolean customerActive,
            Map<VatCategory, TaxDecision> taxes) {
        if (!customerActive) {
            return Result.refused(InvoiceErrors.CUSTOMER_INACTIVE);
        }
        return Result.ok(
                draft(
                        id,
                        null,
                        draft.customerId(),
                        CountryCode.POLAND,
                        draft.dueDate(),
                        InvoiceLine.of(draft.items(), taxes),
                        1));
    }

    /** A customer deactivated after the invoice was created may stay on it. */
    public Result<Invoice> change(
            InvoiceDraft draft, boolean customerActive, Map<VatCategory, TaxDecision> taxes) {
        if (status != InvoiceStatus.DRAFT) {
            return Result.refused(InvoiceErrors.NOT_DRAFT);
        }
        if (orderId != null) {
            return Result.refused(InvoiceErrors.LINES_FROM_ORDER);
        }
        if (!customerActive && !draft.customerId().equals(customerId)) {
            return Result.refused(InvoiceErrors.CUSTOMER_INACTIVE);
        }
        return Result.ok(
                draft(
                        id,
                        null,
                        draft.customerId(),
                        deliveryCountry,
                        draft.dueDate(),
                        InvoiceLine.of(draft.items(), taxes),
                        version));
    }

    /** The only change of an invoice from an order. */
    public Result<Invoice> changeDueDate(LocalDate newDate) {
        return status == InvoiceStatus.DRAFT
                ? Result.ok(
                        draft(id, orderId, customerId, deliveryCountry, newDate, lines, version))
                : Result.refused(InvoiceErrors.NOT_DRAFT);
    }

    /**
     * The buyer and all the rates are the ones of this day, whatever the draft or the order showed.
     * The number comes from the database, because only there no other invoice can take it.
     */
    public Result<Invoice> send(
            LocalDate today,
            Buyer currentBuyer,
            TaxedSale sale,
            Map<VatCategory, TaxDecision> taxes,
            Optional<ExchangeRate> rate) {
        if (status == InvoiceStatus.SENT) {
            return Result.ok(this);
        }
        if (status != InvoiceStatus.DRAFT) {
            return Result.refused(InvoiceErrors.NOT_DRAFT);
        }
        if (dueDate.isBefore(today)) {
            return Result.refused(InvoiceErrors.DUE_DATE_PASSED);
        }
        if (!sale.hasRules()) {
            return Result.refused(InvoiceErrors.COUNTRY_NOT_SUPPORTED);
        }
        if (sale.needsVatNumber() && sale.vatNumber() == VatNumberStatus.NOT_CHECKED) {
            return Result.refused(InvoiceErrors.VAT_NUMBER_NOT_CHECKED);
        }
        if (currency() != Currency.PLN && rate.isEmpty()) {
            return Result.refused(GeneralErrors.EXCHANGE_RATE_MISSING);
        }
        var counted = InvoiceLine.of(items(), taxes);
        return Result.ok(
                new Invoice(
                        id,
                        null,
                        orderId,
                        customerId,
                        InvoiceStatus.SENT,
                        deliveryCountry,
                        today,
                        dueDate,
                        currentBuyer,
                        rate.orElse(null),
                        rate.map(known -> counted.stream().map(line -> line.at(known)).toList())
                                .orElse(counted),
                        version));
    }

    public Result<Invoice> pay() {
        return switch (status) {
            case PAID -> Result.ok(this);
            case SENT -> Result.ok(with(InvoiceStatus.PAID));
            case DRAFT, CANCELLED -> Result.refused(InvoiceErrors.NOT_SENT);
        };
    }

    /** Keeps its number, so the numbers have no gaps. */
    public Result<Invoice> cancel() {
        return switch (status) {
            case CANCELLED -> Result.ok(this);
            case DRAFT, SENT -> Result.ok(with(InvoiceStatus.CANCELLED));
            case PAID -> Result.refused(InvoiceErrors.ALREADY_PAID);
        };
    }

    /** Only a draft may disappear, because it has no number yet. */
    public Result<Invoice> delete() {
        return status == InvoiceStatus.DRAFT
                ? Result.ok(this)
                : Result.refused(InvoiceErrors.NOT_DRAFT);
    }

    /** With 0% the goods have to leave Poland, and somebody has to prove it. */
    public boolean needsEvidence() {
        return (status == InvoiceStatus.SENT || status == InvoiceStatus.PAID)
                && lines.stream().anyMatch(line -> line.tax().basis() == TaxBasis.INTRA_EU_SUPPLY);
    }

    /** The same in all lines. */
    public Currency currency() {
        return lines.getFirst().item().net().currency();
    }

    public List<InvoiceItem> items() {
        return lines.stream().map(InvoiceLine::item).toList();
    }

    public InvoiceTotals totals() {
        return InvoiceTotals.of(lines);
    }

    private static Invoice draft(
            UUID id,
            UUID orderId,
            UUID customerId,
            CountryCode deliveryCountry,
            LocalDate dueDate,
            List<InvoiceLine> lines,
            long version) {
        return new Invoice(
                id,
                null,
                orderId,
                customerId,
                InvoiceStatus.DRAFT,
                deliveryCountry,
                null,
                dueDate,
                null,
                null,
                lines,
                version);
    }

    private Invoice with(InvoiceStatus newStatus) {
        return new Invoice(
                id,
                number,
                orderId,
                customerId,
                newStatus,
                deliveryCountry,
                issueDate,
                dueDate,
                buyer,
                exchangeRate,
                lines,
                version);
    }
}
