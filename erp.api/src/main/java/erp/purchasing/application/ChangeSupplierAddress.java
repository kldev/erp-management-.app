package erp.purchasing.application;

import erp.purchasing.domain.SupplierDetails;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeSupplierAddress {

    private final Suppliers suppliers;
    private final AggregateChange change;

    ChangeSupplierAddress(Suppliers suppliers, AggregateChange change) {
        this.suppliers = suppliers;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, Address.Input address) {
        var checks = new Checks();
        checks.required("version", version);
        var checked = SupplierDetails.checkAddress(checks, address);
        return change.apply(
                checks,
                () -> suppliers.find(id),
                supplier -> supplier.changeAddress(checked),
                supplier -> suppliers.saveAddress(supplier, version));
    }
}
