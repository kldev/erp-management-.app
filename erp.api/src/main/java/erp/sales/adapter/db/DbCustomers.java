package erp.sales.adapter.db;

import erp.sales.application.Customers;
import erp.sales.domain.Customer;
import erp.sales.domain.CustomerDetails;
import erp.shared.application.Chunk;
import erp.shared.domain.Address;
import erp.shared.domain.CountryCode;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.TaxNumber;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads customers from a view and changes them only through procedures. */
@Repository
class DbCustomers implements Customers {

    private final CustomerListView rows;
    private final JdbcClient db;

    DbCustomers(CustomerListView rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
    }

    @Override
    public Optional<Customer> find(UUID id) {
        return rows.findById(id).map(DbCustomers::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Chunk<Customer> list(Filter filter, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by("name", "id"));
        var slice = rows.findBy(CustomerListView.matching(filter), query -> query.slice(pageable));
        return new Chunk<>(
                slice.getContent().stream().map(DbCustomers::toDomain).toList(), slice.hasNext());
    }

    @Override
    public void create(Customer customer) {
        var details = customer.details();
        var address = details.address();
        db.sql("call app.customer_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(
                        customer.id(),
                        details.kind().code(),
                        details.name(),
                        taxCountry(details),
                        taxNumber(details),
                        details.email(),
                        details.phone(),
                        address.street(),
                        address.postalCode(),
                        address.city(),
                        address.country().value())
                .update();
    }

    @Override
    public long saveDetails(Customer customer, long expectedVersion) {
        var details = customer.details();
        var address = details.address();
        return newVersion(
                "call app.customer_change(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                customer.id(),
                expectedVersion,
                details.kind().code(),
                details.name(),
                taxCountry(details),
                taxNumber(details),
                details.email(),
                details.phone(),
                address.street(),
                address.postalCode(),
                address.city(),
                address.country().value());
    }

    @Override
    public long saveIdentity(Customer customer, long expectedVersion) {
        var details = customer.details();
        return newVersion(
                "call app.customer_change_details(?, ?, ?, ?, ?, ?)",
                customer.id(),
                expectedVersion,
                details.kind().code(),
                details.name(),
                taxCountry(details),
                taxNumber(details));
    }

    @Override
    public long saveEmail(Customer customer, long expectedVersion) {
        return newVersion(
                "call app.customer_change_email(?, ?, ?)",
                customer.id(),
                expectedVersion,
                customer.details().email());
    }

    @Override
    public long savePhone(Customer customer, long expectedVersion) {
        return newVersion(
                "call app.customer_change_phone(?, ?, ?)",
                customer.id(),
                expectedVersion,
                customer.details().phone());
    }

    @Override
    public long saveAddress(Customer customer, long expectedVersion) {
        var address = customer.details().address();
        return newVersion(
                "call app.customer_change_address(?, ?, ?, ?, ?, ?)",
                customer.id(),
                expectedVersion,
                address.street(),
                address.postalCode(),
                address.city(),
                address.country().value());
    }

    @Override
    public long saveStatus(Customer customer, long expectedVersion) {
        return newVersion(
                "call app.customer_set_active(?, ?, ?)",
                customer.id(),
                expectedVersion,
                customer.active());
    }

    /** Procedures take the expected version and give back the new one in the same parameter. */
    private long newVersion(String call, Object... parameters) {
        return db.sql(call).params(parameters).query(Long.class).single();
    }

    private static String taxCountry(CustomerDetails details) {
        return details.taxNumber() == null ? null : details.taxNumber().country().value();
    }

    private static String taxNumber(CustomerDetails details) {
        return details.taxNumber() == null ? null : details.taxNumber().number();
    }

    private static Customer toDomain(CustomerListRow row) {
        var details =
                new CustomerDetails(
                        CustomerKind.of(row.kind).orElseThrow(),
                        row.name,
                        row.taxNumber == null
                                ? null
                                : new TaxNumber(new CountryCode(row.taxCountry), row.taxNumber),
                        row.email,
                        row.phone,
                        new Address(
                                row.street,
                                row.postalCode,
                                row.city,
                                new CountryCode(row.country)));
        return new Customer(row.id, details, row.active, row.version);
    }
}
