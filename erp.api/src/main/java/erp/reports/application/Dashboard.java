package erp.reports.application;

import erp.shared.domain.Money;

/**
 * What waits for one person, as numbers of rows on the lists of other modules. Null means that it
 * is not for this person, and zero that nothing waits.
 */
public record Dashboard(
        Long ordersToShip,
        Long productsLowOnStock,
        Long purchasesToApprove,
        Long purchasesToReceive,
        Long ordersToInvoice,
        Long invoiceDrafts,
        OverdueInvoices overdueInvoices,
        Long invoicesWithoutEvidence,
        Money salesThisMonth) {

    /** The amount is gross, in PLN. */
    public record OverdueInvoices(long count, Money gross) {}
}
