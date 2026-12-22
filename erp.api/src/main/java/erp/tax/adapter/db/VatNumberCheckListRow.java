package erp.tax.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.Immutable;

/** A row of the view app.vat_number_check_list. Read only. */
@Entity
@Immutable
@IdClass(VatNumberCheckListRow.Key.class)
@Table(schema = "app", name = "vat_number_check_list")
class VatNumberCheckListRow {

    record Key(String country, String number, LocalDate checkedOn) {}

    @Id String country;
    @Id String number;
    @Id LocalDate checkedOn;

    boolean valid;
    Instant checkedAt;
    String confirmedByName;
    String note;

    protected VatNumberCheckListRow() {}
}
