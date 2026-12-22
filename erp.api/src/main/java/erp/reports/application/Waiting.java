package erp.reports.application;

/** Counts rows of the same views as the lists of other modules, so the numbers are the same. */
public interface Waiting {

    long ordersToShip();

    long ordersToInvoice();

    long productsLowOnStock();

    long purchasesToApprove();

    long purchasesToReceive();

    long invoiceDrafts();

    long invoicesWithoutEvidence();

    Dashboard.OverdueInvoices overdueInvoices();
}
