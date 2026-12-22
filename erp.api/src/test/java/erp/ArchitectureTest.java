package erp;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class ArchitectureTest {

    private static final Pattern TESTS = Pattern.compile(".*/test-classes/(?!erp/probe/).*");
    private static final Pattern PROBE_TEST = Pattern.compile(".*Test(\\$.*)?\\.class");

    /** The application together with the probe module, but without tests and their helpers. */
    private static final JavaClasses ERP =
            new ClassFileImporter()
                    .withImportOption(
                            location -> !location.matches(TESTS) && !location.matches(PROBE_TEST))
                    .importPackages("erp");

    @ParameterizedTest
    @EnumSource
    void applicationFollowsTheRules(ArchitectureRules rule) {
        rule.in("erp").check(ERP);
    }

    /** A rule that finds nothing in broken code would prove nothing about good code. */
    @ParameterizedTest
    @CsvSource({
        "DOMAIN_IS_PLAIN_JAVA, orders.domain.UsesSpring",
        "DOMAIN_IS_PLAIN_JAVA, orders.domain.UsesJdbc",
        "DOMAIN_IS_PLAIN_JAVA, orders.domain.UsesJpa",
        "DOMAIN_IS_PLAIN_JAVA, orders.domain.UsesApplication",
        "APPLICATION_KNOWS_NO_TECHNOLOGY, orders.application.UsesJdbc",
        "APPLICATION_KNOWS_NO_TECHNOLOGY, orders.application.UsesJpa",
        "APPLICATION_KNOWS_NO_TECHNOLOGY, orders.application.UsesHttp",
        "ONLY_ADAPTERS_KNOW_ADAPTERS, orders.application.UsesAdapter",
        "WEB_DOES_NOT_KNOW_DB, orders.adapter.web.UsesDb",
        "DB_DOES_NOT_KNOW_WEB, orders.adapter.db.UsesWeb",
        "MODULES_SEE_ONLY_ROOT_PACKAGES, stock.application.UsesOrdersInside",
        "MODULES_HAVE_NO_CYCLES, stock.application.UsesOrdersInside",
        "REPOSITORIES_CANNOT_SAVE, orders.adapter.db.SavingRepository",
        "ENDPOINTS_SAY_WHO_MAY_CALL_THEM, orders.adapter.web.UnmarkedEndpoint",
        "API_NAMES_ARE_UNIQUE, stock.adapter.web.RepeatedNames.open",
        "API_NAMES_ARE_UNIQUE, stock.adapter.web.RepeatedNames$ChangeRequest",
    })
    void brokenCodeIsFound(ArchitectureRules rule, String brokenClass) {
        var broken = new ClassFileImporter().importPackages("broken");

        var result = rule.in("broken").evaluate(broken);

        assertThat(result.getFailureReport().toString()).contains("broken." + brokenClass);
    }
}
