package erp.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import erp.accounts.application.ChangeAccountRoles;
import erp.accounts.application.ChangeAccountStatus;
import erp.accounts.application.CreateFirstAdministrator;
import erp.accounts.domain.AccountErrors;
import erp.shared.application.Actor;
import erp.shared.application.RefusedException;
import erp.shared.domain.Result;
import erp.testing.ApiSupport;
import erp.testing.Concurrently;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AccountRacesIT extends ApiSupport {

    @Autowired ChangeAccountRoles changeRoles;
    @Autowired ChangeAccountStatus changeStatus;
    @Autowired CreateFirstAdministrator createFirstAdministrator;

    @RepeatedTest(10)
    void twoAdministratorsTakeTheRoleFromEachOther() throws Exception {
        var adam = addAccount("adam@example.com", "administrator");
        var ola = addAccount("ola@example.com", "administrator");

        var results =
                Concurrently.run(
                        List.of(
                                as(adam, () -> changeRoles.handle(ola, 1L, List.of("sales"))),
                                as(ola, () -> changeRoles.handle(adam, 1L, List.of("sales")))));

        assertOneWonAndOneAdministratorIsLeft(results);
    }

    @RepeatedTest(10)
    void blockingAndTakingTheRoleWaitForEachOther() throws Exception {
        var adam = addAccount("adam@example.com", "administrator");
        var ola = addAccount("ola@example.com", "administrator");

        var results =
                Concurrently.run(
                        List.of(
                                as(adam, () -> changeStatus.block(ola, 1L)),
                                as(ola, () -> changeRoles.handle(adam, 1L, List.of("sales")))));

        assertOneWonAndOneAdministratorIsLeft(results);
    }

    @Test
    void parallelWrongPasswordsSuspendSigningIn() throws Exception {
        addAccount("ewa@example.com", "finance");

        var responses =
                Concurrently.run(
                        Collections.<Callable<Integer>>nCopies(
                                20,
                                () -> trySignIn("ewa@example.com", "wrong password").statusCode()));

        assertThat(responses).containsOnly(401);
        assertRefused(trySignIn("ewa@example.com", PASSWORD), 401, "account.invalid_credentials");
    }

    @RepeatedTest(5)
    void twoInstancesStartTogether() throws Exception {
        var outcomes =
                Concurrently.run(
                        List.<Callable<CreateFirstAdministrator.Outcome>>of(
                                () -> createFirstAdministrator.handle("a@example.com", PASSWORD),
                                () -> createFirstAdministrator.handle("b@example.com", PASSWORD)));

        assertThat(outcomes)
                .containsExactlyInAnyOrder(
                        CreateFirstAdministrator.Outcome.CREATED,
                        CreateFirstAdministrator.Outcome.NOT_NEEDED);
        assertThat(administrators()).isEqualTo(1);
    }

    private static void assertOneWonAndOneAdministratorIsLeft(List<Object> results) {
        assertThat(results)
                .containsExactlyInAnyOrder(Result.ok(2L), AccountErrors.LAST_ADMINISTRATOR);
        assertThat(administrators()).isEqualTo(1);
    }

    private static Callable<Object> as(UUID actor, Callable<Result<Long>> work) {
        return () -> {
            try {
                return Actor.callAs(new Actor(actor, Set.of()), work::call);
            } catch (RefusedException e) {
                return e.refusal();
            }
        };
    }

    private static long administrators() {
        return ADMIN.sql(
                        "select count(*) from app.account_roles join app.accounts on id = account_id"
                                + " where role = 'administrator' and status = 'active'")
                .query(Long.class)
                .single();
    }
}
