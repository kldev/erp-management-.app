package erp.reports.application;

import erp.reports.domain.Receivables;
import erp.reports.domain.StockValue;
import java.util.List;

/** Sums over documents of all modules, always in PLN. */
public interface Reports {

    /** From the most valuable category. */
    StockValue stockValue();

    /** Of unpaid invoices, one for each customer and due date, by the name of the customer. */
    List<Receivables.Due> dues();
}
