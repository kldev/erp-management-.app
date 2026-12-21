package erp.accounts.adapter.crypto;

import erp.accounts.domain.PasswordPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class PasswordConfiguration {

    @Bean
    PasswordPolicy passwordPolicy(@Value("${erp.password-min-length}") int minCharacters) {
        return new PasswordPolicy(minCharacters);
    }
}
