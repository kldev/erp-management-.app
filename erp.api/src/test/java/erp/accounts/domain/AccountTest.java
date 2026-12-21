package erp.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Checks;
import erp.shared.domain.FieldError;
import erp.shared.domain.Result;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AccountTest {

    private static final UUID EWA = new UUID(0, 1);
    private static final UUID ADMINISTRATOR = new UUID(0, 2);

    private final Account active = account(AccountStatus.ACTIVE);
    private final Account blocked = account(AccountStatus.BLOCKED);

    @Test
    void rolesAreReplacedAsAWhole() {
        var changed = value(active.changeRoles(ADMINISTRATOR, Set.of(Role.SALES)));

        assertThat(changed.roles()).containsExactly(Role.SALES);
    }

    @Test
    void nobodyChangesTheirOwnAccess() {
        assertThat(active.changeRoles(EWA, Set.of(Role.ADMINISTRATOR)))
                .isEqualTo(Result.refused(AccountErrors.OWN_ROLES));
        assertThat(active.block(EWA)).isEqualTo(Result.refused(AccountErrors.OWN_STATUS));
        assertThat(blocked.unblock(EWA)).isEqualTo(Result.refused(AccountErrors.OWN_STATUS));
        assertThat(active.requirePasswordChange(EWA))
                .isEqualTo(Result.refused(AccountErrors.OWN_PASSWORD));
    }

    @Test
    void blockingAndUnblocking() {
        assertThat(active.block(ADMINISTRATOR)).isEqualTo(Result.ok(blocked));
        assertThat(blocked.unblock(ADMINISTRATOR)).isEqualTo(Result.ok(active));
    }

    @Test
    void repetitionIsCheckedBeforeThePerson() {
        assertThat(active.changeRoles(EWA, active.roles())).isEqualTo(Result.ok(active));
        assertThat(active.unblock(EWA)).isEqualTo(Result.ok(active));
        assertThat(blocked.block(EWA)).isEqualTo(Result.ok(blocked));
    }

    @Test
    void allErrorsOfDetailsAndRolesAtOnce() {
        var checks = new Checks();
        AccountDetails.check(checks, "ewa", " ");
        AccountDetails.checkRoles(checks, Arrays.asList("sales", "boss", null));

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("email", "general.invalid_format"),
                        new FieldError("name", "general.required"),
                        new FieldError("roles[1]", "account.unknown_role"),
                        new FieldError("roles[2]", "account.unknown_role"));
    }

    @Test
    void roleIsRequired() {
        var checks = new Checks();
        AccountDetails.checkRoles(checks, List.of());
        AccountDetails.checkRoles(checks, null);

        assertThat(checks.errors())
                .containsOnly(new FieldError("roles", "account.role_required"))
                .hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "ewa",
                "ewa@",
                "@example.com",
                "ewa@example",
                "e wa@example.com",
                "a@b@c.pl"
            })
    void wrongEmail(String email) {
        var checks = new Checks();
        AccountDetails.check(checks, email, "Ewa");

        assertThat(checks.errors())
                .containsExactly(new FieldError("email", "general.invalid_format"));
    }

    @Test
    void textIsTrimmedLimitedAndWithoutControlCharacters() {
        var checks = new Checks();
        assertThat(AccountDetails.check(checks, " ewa@example.com ", " Ewa "))
                .isEqualTo(new AccountDetails("ewa@example.com", "Ewa"));
        assertThat(checks.failed()).isFalse();

        AccountDetails.check(checks, "a".repeat(250) + "@example.com", "Ewa\u0000");
        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("email", "general.too_long"),
                        new FieldError("name", "general.invalid_format"));
    }

    private static Account value(Result<Account> result) {
        return ((Result.Ok<Account>) result).value();
    }

    private static Account account(AccountStatus status) {
        return new Account(EWA, "ewa@example.com", "Ewa", status, Set.of(Role.FINANCE), false, 3);
    }
}
