package erp.purchasing.application;

import erp.purchasing.domain.Supplier;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;

@Service
public class ChangeSupplierStatus {

    private final Suppliers suppliers;
    private final AggregateChange change;

    ChangeSupplierStatus(Suppliers suppliers, AggregateChange change) {
        this.suppliers = suppliers;
        this.change = change;
    }

    public Result<Long> activate(UUID id, Long version) {
        return apply(id, version, Supplier::activate);
    }

    public Result<Long> deactivate(UUID id, Long version) {
        return apply(id, version, Supplier::deactivate);
    }

    private Result<Long> apply(
            UUID id, Long version, Function<Supplier, Result<Supplier>> decision) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> suppliers.find(id),
                decision,
                supplier -> suppliers.saveStatus(supplier, version));
    }
}
