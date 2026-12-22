package erp.reports.adapter.db;

import erp.reports.application.Dashboard;
import erp.reports.application.Waiting;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import org.springframework.stereotype.Component;

@Component
class DbWaiting implements Waiting {

    private final WaitingView rows;

    DbWaiting(WaitingView rows) {
        this.rows = rows;
    }

    @Override
    public long ordersToShip() {
        return rows.ordersToShip();
    }

    @Override
    public long ordersToInvoice() {
        return rows.ordersToInvoice();
    }

    @Override
    public long productsLowOnStock() {
        return rows.productsLowOnStock();
    }

    @Override
    public long purchasesToApprove() {
        return rows.purchasesToApprove();
    }

    @Override
    public long purchasesToReceive() {
        return rows.purchasesToReceive();
    }

    @Override
    public long invoiceDrafts() {
        return rows.invoiceDrafts();
    }

    @Override
    public long invoicesWithoutEvidence() {
        return rows.invoicesWithoutEvidence();
    }

    @Override
    public Dashboard.OverdueInvoices overdueInvoices() {
        var sum = rows.overdueInvoices();
        return new Dashboard.OverdueInvoices(sum.count(), new Money(sum.gross(), Currency.PLN));
    }
}
