package erp.accounts.adapter.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

class BCryptPasswordHasherTest {

    private final BCryptPasswordHasher hasher = new BCryptPasswordHasher(4);

    @Test
    void matchesOnlyItsOwnPassword() {
        var hash = hasher.hash("correct horse battery");

        assertThat(hasher.matches("correct horse battery", hash)).isTrue();
        assertThat(hasher.matches("wrong horse battery", hash)).isFalse();
    }

    @Test
    void nothingMatchesWithoutAHash() {
        assertThat(hasher.matches("correct horse battery", null)).isFalse();
        assertThat(hasher.matches("nobody", null)).isFalse();
    }

    /** Other tests use a low cost to be quick, so this one looks at the real setting. */
    @Test
    void applicationUsesAHighCost() throws IOException {
        var settings =
                new YamlPropertySourceLoader()
                        .load("application", new ClassPathResource("application.yaml"))
                        .getFirst();

        assertThat(settings.getProperty("erp.password-strength")).isEqualTo(12);
    }
}
