package erp.purchasing.application;

import erp.purchasing.domain.SupplierDetails;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeSupplierEmail {

    private final Suppliers suppliers;
    private final AggregateChange change;

    ChangeSupplierEmail(Suppliers suppliers, AggregateChange change) {
        this.suppliers = suppliers;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, String email) {
        var checks = new Checks();
        checks.required("version", version);
        var checked = SupplierDetails.checkEmail(checks, email);
        return change.apply(
                checks,
                () -> suppliers.find(id),
                supplier -> supplier.changeEmail(checked),
                supplier -> suppliers.saveEmail(supplier, version));
    }
}
