package erp.reports.application;

import erp.reports.domain.Receivables;
import erp.shared.application.Today;
import org.springframework.stereotype.Service;

@Service
public class ShowReceivables {

    private final Reports reports;
    private final Today today;

    ShowReceivables(Reports reports, Today today) {
        this.reports = reports;
        this.today = today;
    }

    public Receivables handle() {
        return Receivables.of(today.date(), reports.dues());
    }
}
