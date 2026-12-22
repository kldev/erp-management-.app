package erp.reports.application;

import erp.reports.domain.Period;
import erp.reports.domain.Sales;
import erp.shared.domain.Result;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class ShowSales {

    private final Reports reports;

    ShowSales(Reports reports) {
        this.reports = reports;
    }

    public Result<Sales> handle(LocalDate from, LocalDate to) {
        return switch (Period.check(from, to)) {
            case Result.Ok(var period) -> Result.ok(reports.sales(period));
            case Result.Refused(var refusal) -> Result.refused(refusal);
        };
    }
}
