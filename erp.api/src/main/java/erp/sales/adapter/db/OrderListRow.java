package erp.sales.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.order_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "order_list")
class OrderListRow {

    @Id UUID id;

    String number;
    UUID requestKey;
    UUID customerId;
    String status;
    boolean pickup;
    String street;
    String postalCode;
    String city;
    String country;
    String currency;
    long version;
    UUID createdBy;

    protected OrderListRow() {}
}
