package erp.sales;

import static erp.sales.CustomerRows.addCompany;
import static erp.sales.CustomerRows.addPerson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.testing.DatabaseSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

/** What customers expect from the database itself, without the application in between. */
class CustomerTablesIT extends DatabaseSupport {

    record Change(String operation, String changes) {}

    @Test
    void aTaxNumberBelongsToOneCustomerAlsoAnInactiveOne() {
        addCompany("Biuro Plus", "PL", "1234563218");
        ADMIN.sql("update app.customers set active = false").update();

        assertThatThrownBy(() -> addCompany("Biuro Minus", "PL", "1234563218"))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_customer_tax_number");
        // The same digits in another country are another number.
        addCompany("Büro Plus", "SK", "1234563218");
    }

    @Test
    void personsMayRepeat() {
        addPerson("Jan Nowak");
        addPerson("Jan Nowak");

        assertThat(ADMIN.sql("select count(*) from app.customers").query(Integer.class).single())
                .isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "kind = 'shop'",
                "kind = 'person'",
                "tax_country = null",
                "tax_number = null",
                "tax_country = null, tax_number = null",
            })
    void wrongDataOfACompanyIsStopped(String change) {
        addCompany("Biuro Plus", "PL", "1234563218");

        assertThatThrownBy(() -> ADMIN.sql("update app.customers set " + change).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "kind = 'company'",
                "tax_country = 'PL'",
                "tax_number = '1234563218'",
                "tax_country = 'PL', tax_number = '1234563218'",
            })
    void aTaxNumberOfAPersonIsStopped(String change) {
        addPerson("Jan Nowak");

        assertThatThrownBy(() -> ADMIN.sql("update app.customers set " + change).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theViewSortsNamesInPolishOrder() {
        var names = List.of("Cyna", "Ćma", "Lampa", "LED tape", "Lustro", "Ławka", "Łódź", "Mata");
        names.reversed().forEach(CustomerRows::addPerson);

        assertThat(
                        ADMIN.sql("select name from app.customer_list order by name")
                                .query(String.class)
                                .list())
                .isEqualTo(names);
    }

    @Test
    void theSearchedNumberHasThePrefixUsedInTheEu() {
        addCompany("A", "DE", "123456789");
        addCompany("B", "GR", "123456789");
        addPerson("C");

        assertThat(
                        ADMIN.sql("select tax_id from app.customer_list order by name")
                                .query(String.class)
                                .list())
                .containsExactly("DE123456789", "EL123456789", null);
    }

    @Test
    void historyKeepsTheOldAndTheNewValueOfWhatChanged() {
        var company = addCompany("Biuro Plus", "PL", "1234563218");
        ADMIN.sql("update app.customers set city = 'Gdańsk', version = 2").update();
        ADMIN.sql(
                        "update app.customers set kind = 'person', tax_country = null,"
                                + " tax_number = null, version = 3")
                .update();
        // The version alone is not a change of data.
        ADMIN.sql("update app.customers set version = 4").update();

        var changes = changesOf(company);
        assertThat(changes)
                .extracting(Change::operation)
                .containsExactly("insert", "update", "update");
        assertThat(changes.get(1).changes())
                .isEqualTo("{\"city\": {\"new\": \"Gdańsk\", \"old\": \"Kraków\"}}");
        assertThat(changes.get(2).changes())
                .isEqualTo(
                        "{\"kind\": {\"new\": \"person\", \"old\": \"company\"},"
                                + " \"tax_number\": {\"new\": null, \"old\": \"1234563218\"},"
                                + " \"tax_country\": {\"new\": null, \"old\": \"PL\"}}");
    }

    /** A new column without its place in the history fails here. */
    @Test
    void historyKnowsEveryColumnWithData() {
        addCompany("Biuro Plus", "PL", "1234563218");

        var columns =
                ADMIN.sql(
                                """
                                select column_name from information_schema.columns
                                where table_schema = 'app' and table_name = 'customers'
                                  and column_name not in ('id', 'version', 'created_at', 'created_by')
                                """)
                        .query(String.class)
                        .list();
        assertThat(
                        ADMIN.sql("select jsonb_object_keys(changes) from audit.change_log")
                                .query(String.class)
                                .list())
                .containsAll(columns);
    }

    private static List<Change> changesOf(UUID id) {
        return ADMIN.sql(
                        "select operation, changes::text from audit.change_log"
                                + " where table_name = 'customers' and row_id = ? order by id")
                .param(id)
                .query(Change.class)
                .list();
    }
}
