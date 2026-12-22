package erp.purchasing.adapter.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ApprovalLimitConfigurationTest {

    private final ApprovalLimitConfiguration configuration = new ApprovalLimitConfiguration();

    /** With zero nobody approves a purchase of their own. */
    @ParameterizedTest
    @ValueSource(strings = {"0", "10000", "10000.00"})
    void readsTheLimit(String amount) {
        assertThat(configuration.approvalLimit(amount).forAuthor().amount())
                .isEqualByComparingTo(amount);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-1", "10 000", "10000,00", "0.001"})
    void aWrongLimitStopsTheApplication(String amount) {
        assertThatThrownBy(() -> configuration.approvalLimit(amount))
                .hasMessageContaining("erp.author-approval-limit");
    }
}
