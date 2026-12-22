package erp.reports.application;

import erp.reports.domain.Period;
import erp.shared.application.Actor;
import erp.shared.application.Today;
import erp.shared.domain.Permission;
import java.time.YearMonth;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShowDashboard {

    private final Waiting waiting;
    private final Reports reports;
    private final Today today;

    ShowDashboard(Waiting waiting, Reports reports, Today today) {
        this.waiting = waiting;
        this.reports = reports;
        this.today = today;
    }

    /** One transaction, so all the numbers need only one connection. */
    @Transactional(readOnly = true)
    public Dashboard handle() {
        var actor = Actor.current();
        return new Dashboard(
                ifCan(actor, Permission.ORDERS_MANAGE, waiting::ordersToShip),
                ifCan(actor, Permission.CATALOG_READ, waiting::productsLowOnStock),
                ifCan(actor, Permission.PURCHASES_APPROVE, waiting::purchasesToApprove),
                ifCan(actor, Permission.PURCHASES_RECEIVE, waiting::purchasesToReceive),
                ifCan(actor, Permission.INVOICES_MANAGE, waiting::ordersToInvoice),
                ifCan(actor, Permission.INVOICES_MANAGE, waiting::invoiceDrafts),
                ifCan(actor, Permission.INVOICES_READ, waiting::overdueInvoices),
                ifCan(actor, Permission.INVOICES_MANAGE, waiting::invoicesWithoutEvidence),
                ifCan(actor, Permission.REPORTS_READ, () -> reports.netSales(thisMonth())));
    }

    /** Without the permission the question is not even asked. */
    private static <T> T ifCan(Actor actor, Permission permission, Supplier<T> question) {
        return actor.can(permission) ? question.get() : null;
    }

    private Period thisMonth() {
        var month = YearMonth.from(today.date());
        return new Period(month.atDay(1), month.atEndOfMonth());
    }
}
