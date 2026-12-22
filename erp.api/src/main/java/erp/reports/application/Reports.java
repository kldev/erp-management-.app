package erp.reports.application;

import erp.reports.domain.Period;
import erp.reports.domain.Receivables;
import erp.reports.domain.Sales;
import erp.reports.domain.StockValue;
import erp.shared.domain.Money;
import java.util.List;

/** Sums over documents of all modules, always in PLN. */
public interface Reports {

    /** All of it from the same moment. */
    Sales sales(Period period);

    /** Only the net total of {@link #sales}. */
    Money netSales(Period period);

    /** From the most valuable category. */
    StockValue stockValue();

    /** Of unpaid invoices, one for each customer and due date, by the name of the customer. */
    List<Receivables.Due> dues();
}
