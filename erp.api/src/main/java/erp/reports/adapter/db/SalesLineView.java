package erp.reports.adapter.db;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Reads the view app.sales_line_list. Extends Repository, so there is no save. */
interface SalesLineView extends Repository<SalesLineRow, SalesLineRow.Key> {

    record Totals(long invoices, BigDecimal net, BigDecimal vat, BigDecimal services) {}

    record MonthSum(int year, int month, BigDecimal net) {}

    record CustomerSum(UUID id, String name, BigDecimal net) {}

    record ProductSum(String sku, String name, long pieces, BigDecimal net) {}

    @Query(
            """
            select count(distinct row.invoiceId), coalesce(sum(row.net), 0), coalesce(sum(row.vat), 0),
                coalesce(sum(case when row.sku is null then row.net else 0 end), 0)
            from SalesLineRow row
            where row.issueDate between :from and :to
            """)
    Totals sum(LocalDate from, LocalDate to);

    @Query(
            """
            select year(row.issueDate), month(row.issueDate), sum(row.net)
            from SalesLineRow row
            where row.issueDate between :from and :to
            group by year(row.issueDate), month(row.issueDate)
            """)
    List<MonthSum> sumByMonth(LocalDate from, LocalDate to);

    @Query(
            """
            select row.customerId, row.customerName, sum(row.net)
            from SalesLineRow row
            where row.issueDate between :from and :to
            group by row.customerId, row.customerName
            order by sum(row.net) desc, row.customerName, row.customerId
            """)
    List<CustomerSum> sumByCustomer(LocalDate from, LocalDate to, Limit limit);

    /** The name may have changed in the meantime, and one of them is enough. */
    @Query(
            """
            select row.sku, max(row.name), sum(row.quantity), sum(row.net)
            from SalesLineRow row
            where row.issueDate between :from and :to and row.sku is not null
            group by row.sku
            order by sum(row.net) desc, row.sku
            """)
    List<ProductSum> sumByProduct(LocalDate from, LocalDate to, Limit limit);
}
