package erp.purchasing.application;

import erp.purchasing.domain.Supplier;
import erp.purchasing.domain.SupplierDetails;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class CreateSupplier {

    private final Suppliers suppliers;
    private final WriteSession writeSession;

    CreateSupplier(Suppliers suppliers, WriteSession writeSession) {
        this.suppliers = suppliers;
        this.writeSession = writeSession;
    }

    /** Returns the identifier of the new supplier. Its version is 1. */
    public Result<UUID> handle(SupplierDetails.Input input) {
        var checks = new Checks();
        var details = SupplierDetails.check(checks, input);
        if (checks.failed()) {
            return checks.refused();
        }
        var supplier = Supplier.create(Uuid7.create(), details);
        return Result.ok(
                writeSession.execute(() -> {
                    suppliers.create(supplier);
                    return supplier.id();
                }));
    }
}
