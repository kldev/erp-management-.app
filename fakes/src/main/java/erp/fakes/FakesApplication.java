package erp.fakes;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stands in for services of other companies in local work, tests and demos. It speaks their format,
 * but everything it says is made up.
 */
@SpringBootApplication
@RestController
public class FakesApplication {

    public static void main(String[] args) {
        SpringApplication.run(FakesApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("Europe/Warsaw"));
    }

    @GetMapping("/health")
    String health() {
        return "UP";
    }
}
