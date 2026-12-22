package erp.purchasing.adapter.db;

import erp.purchasing.application.Suppliers;
import erp.purchasing.domain.Supplier;
import erp.purchasing.domain.SupplierDetails;
import erp.purchasing.domain.SupplierIdentity;
import erp.shared.application.Chunk;
import erp.shared.domain.Address;
import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxNumber;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads suppliers from a view and changes them only through procedures. */
@Repository
class DbSuppliers implements Suppliers {

    private final SupplierListView rows;
    private final JdbcClient db;

    DbSuppliers(SupplierListView rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
    }

    @Override
    public Optional<Supplier> find(UUID id) {
        return rows.findById(id).map(DbSuppliers::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Chunk<Supplier> list(Filter filter, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by("name", "id"));
        var slice = rows.findBy(SupplierListView.matching(filter), query -> query.slice(pageable));
        return new Chunk<>(
                slice.getContent().stream().map(DbSuppliers::toDomain).toList(), slice.hasNext());
    }

    @Override
    public void create(Supplier supplier) {
        var details = supplier.details();
        var identity = details.identity();
        var address = details.address();
        db.sql("call app.supplier_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(
                        supplier.id(),
                        identity.name(),
                        identity.taxNumber().country().value(),
                        identity.taxNumber().number(),
                        details.email(),
                        details.phone(),
                        address.street(),
                        address.postalCode(),
                        address.city(),
                        address.country().value())
                .update();
    }

    @Override
    public long saveIdentity(Supplier supplier, long expectedVersion) {
        var identity = supplier.details().identity();
        return newVersion(
                "call app.supplier_change_details(?, ?, ?, ?, ?)",
                supplier.id(),
                expectedVersion,
                identity.name(),
                identity.taxNumber().country().value(),
                identity.taxNumber().number());
    }

    @Override
    public long saveEmail(Supplier supplier, long expectedVersion) {
        return newVersion(
                "call app.supplier_change_email(?, ?, ?)",
                supplier.id(),
                expectedVersion,
                supplier.details().email());
    }

    @Override
    public long savePhone(Supplier supplier, long expectedVersion) {
        return newVersion(
                "call app.supplier_change_phone(?, ?, ?)",
                supplier.id(),
                expectedVersion,
                supplier.details().phone());
    }

    @Override
    public long saveAddress(Supplier supplier, long expectedVersion) {
        var address = supplier.details().address();
        return newVersion(
                "call app.supplier_change_address(?, ?, ?, ?, ?, ?)",
                supplier.id(),
                expectedVersion,
                address.street(),
                address.postalCode(),
                address.city(),
                address.country().value());
    }

    @Override
    public long saveStatus(Supplier supplier, long expectedVersion) {
        return newVersion(
                "call app.supplier_set_active(?, ?, ?)",
                supplier.id(),
                expectedVersion,
                supplier.active());
    }

    /** Procedures take the expected version and give back the new one in the same parameter. */
    private long newVersion(String call, Object... parameters) {
        return db.sql(call).params(parameters).query(Long.class).single();
    }

    private static Supplier toDomain(SupplierListRow row) {
        var details =
                new SupplierDetails(
                        new SupplierIdentity(
                                row.name,
                                new TaxNumber(new CountryCode(row.taxCountry), row.taxNumber)),
                        row.email,
                        row.phone,
                        new Address(
                                row.street,
                                row.postalCode,
                                row.city,
                                new CountryCode(row.country)));
        return new Supplier(row.id, details, row.active, row.version);
    }
}
