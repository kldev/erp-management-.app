package erp.sales.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.customer_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "customer_list")
class CustomerListRow {

    @Id UUID id;

    String kind;
    String name;
    String taxCountry;
    String taxNumber;

    /** Only to be searched. */
    String taxId;

    String email;
    String phone;
    String street;
    String postalCode;
    String city;
    String country;
    boolean active;
    long version;

    protected CustomerListRow() {}
}
