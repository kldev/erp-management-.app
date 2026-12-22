package erp.purchasing.application;

import erp.purchasing.domain.Supplier;
import erp.shared.application.Chunk;
import java.util.Optional;
import java.util.UUID;

/**
 * Port. Methods that change data need an open write session. The ones with a version return the new
 * one.
 */
public interface Suppliers {

    /** A null field means no filter. The text is a part of the name, e-mail or tax number. */
    record Filter(String text, Boolean active) {}

    Optional<Supplier> find(UUID id);

    Chunk<Supplier> list(Filter filter, int page, int size);

    void create(Supplier supplier);

    long saveIdentity(Supplier supplier, long expectedVersion);

    long saveEmail(Supplier supplier, long expectedVersion);

    long savePhone(Supplier supplier, long expectedVersion);

    long saveAddress(Supplier supplier, long expectedVersion);

    long saveStatus(Supplier supplier, long expectedVersion);
}
