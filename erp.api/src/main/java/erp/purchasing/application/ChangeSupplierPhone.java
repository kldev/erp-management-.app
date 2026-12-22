package erp.purchasing.application;

import erp.purchasing.domain.SupplierDetails;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeSupplierPhone {

    private final Suppliers suppliers;
    private final AggregateChange change;

    ChangeSupplierPhone(Suppliers suppliers, AggregateChange change) {
        this.suppliers = suppliers;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, String phone) {
        var checks = new Checks();
        checks.required("version", version);
        var checked = SupplierDetails.checkPhone(checks, phone);
        return change.apply(
                checks,
                () -> suppliers.find(id),
                supplier -> supplier.changePhone(checked),
                supplier -> suppliers.savePhone(supplier, version));
    }
}
