package erp.sales.application;

import erp.sales.domain.Customer;
import erp.shared.application.Chunk;
import erp.shared.domain.CustomerKind;
import java.util.Optional;
import java.util.UUID;

/**
 * Port. Methods that change data need an open write session. The ones with a version return the new
 * one.
 */
public interface Customers {

    /** A null field means no filter. The text is a part of the name, e-mail or tax number. */
    record Filter(String text, CustomerKind kind, Boolean active) {}

    Optional<Customer> find(UUID id);

    Chunk<Customer> list(Filter filter, int page, int size);

    void create(Customer customer);

    long saveDetails(Customer customer, long expectedVersion);

    long saveIdentity(Customer customer, long expectedVersion);

    long saveEmail(Customer customer, long expectedVersion);

    long savePhone(Customer customer, long expectedVersion);

    long saveAddress(Customer customer, long expectedVersion);

    long saveStatus(Customer customer, long expectedVersion);
}
