package erp.purchasing.application;

import erp.purchasing.domain.SupplierIdentity;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.TaxNumber;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Which company the supplier is: the name and the tax number. */
@Service
public class ChangeSupplierDetails {

    private final Suppliers suppliers;
    private final AggregateChange change;

    ChangeSupplierDetails(Suppliers suppliers, AggregateChange change) {
        this.suppliers = suppliers;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, String name, TaxNumber.Input taxNumber) {
        var checks = new Checks();
        checks.required("version", version);
        var checked = SupplierIdentity.check(checks, name, taxNumber);
        return change.apply(
                checks,
                () -> suppliers.find(id),
                supplier -> supplier.changeIdentity(checked),
                supplier -> suppliers.saveIdentity(supplier, version));
    }
}
