package erp.invoicing.domain;

import erp.shared.domain.Address;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.TaxNumber;

/** The customer as written on a sent invoice. A person has no tax number. */
public record Buyer(CustomerKind kind, String name, TaxNumber taxNumber, Address address) {}
