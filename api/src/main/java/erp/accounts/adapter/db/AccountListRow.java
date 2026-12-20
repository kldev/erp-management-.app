package erp.accounts.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.account_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "account_list")
class AccountListRow {

    @Id UUID id;

    String email;
    String name;
    String status;
    String[] roles;
    boolean mustChangePassword;
    long version;

    protected AccountListRow() {}
}
