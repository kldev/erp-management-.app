package erp;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.adapter.web.PublicEndpoint;
import erp.shared.adapter.web.RequirePermission;
import erp.testing.ApiSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Goes through all the endpoints of the application, so a new one is covered from the start. */
class EndpointAccessIT extends ApiSupport {

    record Endpoint(String method, String path, boolean open, boolean needsPermission) {}

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapping;

    @Test
    void strangerGetsNowhere() throws Exception {
        for (var endpoint : endpoints()) {
            if (!endpoint.open()) {
                assertRefused(
                        call(null, endpoint.method(), endpoint.path(), "{broken"),
                        401,
                        "general.not_signed_in");
            }
        }
    }

    @Test
    void personWithoutPermissionsIsRefusedBeforeTheBodyIsRead() throws Exception {
        addAccount("hanna@example.com", "hr");
        var key = signIn("hanna@example.com");

        for (var endpoint : withPermission()) {
            assertRefused(
                    call(key, endpoint.method(), endpoint.path(), "{broken"),
                    403,
                    "general.not_allowed");
        }
    }

    @Test
    void temporaryPasswordOpensOnlyOwnAccount() throws Exception {
        requirePasswordChange(addAccount("adam@example.com", "administrator"));
        var key = signIn("adam@example.com");

        for (var endpoint : withPermission()) {
            assertRefused(
                    call(key, endpoint.method(), endpoint.path(), "{broken"),
                    403,
                    "account.password_change_required");
        }
        assertRefused(call(key, "GET", "/api/dashboard"), 403, "account.password_change_required");
        var me = call(key, "GET", "/api/auth/me");
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(json(me).get("mustChangePassword").asBoolean()).isTrue();
        assertThat(call(key, "POST", "/api/auth/sign-out").statusCode()).isEqualTo(204);
    }

    @Test
    void foreignPageCannotChangeAnything() throws Exception {
        addAccount("adam@example.com", "administrator");
        var key = signIn("adam@example.com");

        for (var endpoint : endpoints()) {
            if (!endpoint.method().equals("GET")) {
                var response =
                        send(
                                request(endpoint.method(), endpoint.path(), "{}")
                                        .header("Cookie", "erp.session=" + key)
                                        .header("Origin", "https://evil.example"));
                assertRefused(response, 403, "general.foreign_origin");
            }
        }
    }

    private List<Endpoint> withPermission() {
        var found = endpoints().stream().filter(Endpoint::needsPermission).toList();
        assertThat(found).hasSizeGreaterThanOrEqualTo(8);
        return found;
    }

    private List<Endpoint> endpoints() {
        var found = new ArrayList<Endpoint>();
        mapping.getHandlerMethods()
                .forEach((info, handler) -> {
                    for (var path : info.getPatternValues()) {
                        if (path.startsWith("/api/")) {
                            found.add(
                                    new Endpoint(
                                            info.getMethodsCondition()
                                                    .getMethods()
                                                    .iterator()
                                                    .next()
                                                    .name(),
                                            path.replaceAll(
                                                    "\\{\\w+}", UUID.randomUUID().toString()),
                                            handler.hasMethodAnnotation(PublicEndpoint.class),
                                            handler.hasMethodAnnotation(RequirePermission.class)));
                        }
                    }
                });
        assertThat(found).hasSizeGreaterThanOrEqualTo(12);
        return found;
    }
}
