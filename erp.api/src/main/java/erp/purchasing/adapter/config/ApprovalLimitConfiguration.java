package erp.purchasing.adapter.config;

import erp.purchasing.application.ApprovalLimit;
import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ApprovalLimitConfiguration {

    private static final BigDecimal MAX = new BigDecimal("999999999999.99");

    /** A wrong amount stops the application, so nobody works without the limit by mistake. */
    @Bean
    ApprovalLimit approvalLimit(@Value("${erp.author-approval-limit}") String amount) {
        var checks = new Checks();
        var limit =
                Money.check(
                        checks,
                        "erp.author-approval-limit",
                        new Money.Input(amount, Currency.PLN.name()),
                        Currency.PLN,
                        MAX);
        if (checks.failed()) {
            throw new IllegalStateException("Wrong settings: " + checks.errors());
        }
        return () -> limit;
    }
}
