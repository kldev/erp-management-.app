package erp.invoicing.application;

import erp.invoicing.domain.Invoice;
import java.util.UUID;

/** Port. Methods that change data need an open write session. */
public interface Invoices {

    /** Also a draft is active, only a cancelled invoice is not. */
    boolean hasActiveFor(UUID orderId);

    void create(Invoice invoice);
}
