package erp.accounts.adapter.startup;

import erp.accounts.application.CreateFirstAdministrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Runs before the application reports that it is ready. */
@Component
class FirstAdministratorRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FirstAdministratorRunner.class);

    private final CreateFirstAdministrator createFirstAdministrator;
    private final String email;
    private final String password;

    FirstAdministratorRunner(
            CreateFirstAdministrator createFirstAdministrator,
            @Value("${erp.first-administrator.email}") String email,
            @Value("${erp.first-administrator.password}") String password) {
        this.createFirstAdministrator = createFirstAdministrator;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        switch (createFirstAdministrator.handle(email, password)) {
            case CREATED -> log.info("Created the first administrator");
            case NOT_CONFIGURED ->
                    log.warn(
                            "There are no accounts. Set ERP_ADMIN_EMAIL and ERP_ADMIN_PASSWORD"
                                    + " and start again");
            case NOT_NEEDED -> {}
        }
    }
}
