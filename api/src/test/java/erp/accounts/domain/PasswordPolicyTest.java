package erp.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy(12);

    @Test
    void atLeastTheConfiguredNumberOfCharacters() {
        assertThat(policy.accepts("a".repeat(11))).isFalse();
        assertThat(policy.accepts("a".repeat(12))).isTrue();
        // One character outside the basic plane takes two places in a Java text.
        assertThat(policy.accepts("\uD83D\uDE00".repeat(11))).isFalse();
        assertThat(policy.accepts("\uD83D\uDE00".repeat(12))).isTrue();
    }

    @Test
    void atMostSeventyTwoBytes() {
        assertThat(policy.accepts("a".repeat(72))).isTrue();
        assertThat(policy.accepts("a".repeat(73))).isFalse();
        // Two bytes each in UTF-8.
        assertThat(policy.accepts("\u0105".repeat(36))).isTrue();
        assertThat(policy.accepts("\u0105".repeat(37))).isFalse();
    }
}
