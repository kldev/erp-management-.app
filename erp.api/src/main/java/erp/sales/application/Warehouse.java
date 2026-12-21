package erp.sales.application;

import erp.shared.domain.Address;

/** Port. The place where customers pick up their goods. */
public interface Warehouse {

    Address address();
}
