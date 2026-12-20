package erp.accounts.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import erp.shared.application.Actor;
import erp.shared.application.RefusedException;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Permission;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.web.method.HandlerMethod;

class PermissionInterceptorTest {

    static class Forgotten {
        public void open() {}
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void endpointWithoutAMarkIsClosedEvenForSomebodyWhoMayEverything() throws Exception {
        var actor = new Actor(new UUID(0, 1), EnumSet.allOf(Permission.class));
        SecurityContextHolder.getContext()
                .setAuthentication(
                        new PreAuthenticatedAuthenticationToken(
                                new SignedInPerson(actor, false), null, List.of()));

        assertThat(refusalOfForgotten()).isEqualTo(GeneralErrors.NOT_ALLOWED);
    }

    @Test
    void endpointWithoutAMarkIsClosedForAStranger() throws Exception {
        assertThat(refusalOfForgotten()).isEqualTo(GeneralErrors.NOT_SIGNED_IN);
    }

    private static Object refusalOfForgotten() throws Exception {
        var endpoint = new HandlerMethod(new Forgotten(), "open");
        return catchThrowableOfType(
                        RefusedException.class,
                        () ->
                                new PermissionInterceptor()
                                        .preHandle(
                                                new MockHttpServletRequest(),
                                                new MockHttpServletResponse(),
                                                endpoint))
                .refusal();
    }
}
