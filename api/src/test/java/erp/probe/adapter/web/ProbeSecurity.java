package erp.probe.adapter.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/** Opens the probe endpoints, so they test the common parts without accounts. */
@Configuration
class ProbeSecurity {

    @Bean
    @Order(1)
    SecurityFilterChain probe(HttpSecurity http) {
        return http.securityMatcher("/probe/**")
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }
}
