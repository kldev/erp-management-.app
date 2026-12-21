package erp.accounts.adapter.db;

import erp.accounts.domain.AccountErrors;
import erp.shared.adapter.db.DatabaseRefusal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cases that only the database can decide between concurrent requests. */
@Configuration
class AccountDatabaseRefusals {

    @Bean
    DatabaseRefusal accountEmailTaken() {
        return DatabaseRefusal.forConstraint("ux_account_email", AccountErrors.EMAIL_TAKEN);
    }

    @Bean
    DatabaseRefusal lastAdministrator() {
        return DatabaseRefusal.forState("ER004", AccountErrors.LAST_ADMINISTRATOR);
    }
}
