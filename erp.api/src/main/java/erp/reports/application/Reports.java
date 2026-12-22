package erp.reports.application;

import erp.reports.domain.StockValue;

/** Sums over documents of all modules, always in PLN. */
public interface Reports {

    /** From the most valuable category. */
    StockValue stockValue();
}
