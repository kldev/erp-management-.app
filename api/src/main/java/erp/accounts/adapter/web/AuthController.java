package erp.accounts.adapter.web;

import erp.accounts.application.Accounts;
import erp.accounts.application.ChangeOwnPassword;
import erp.accounts.application.Sessions;
import erp.accounts.application.SignIn;
import erp.accounts.domain.Role;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.PublicEndpoint;
import erp.shared.adapter.web.SignedIn;
import erp.shared.application.Actor;
import erp.shared.domain.Permission;
import erp.shared.domain.Result;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    record SignInRequest(String email, String password) {

        /** A record prints all its fields, and a password must not get to a log. */
        @Override
        public String toString() {
            return "SignInRequest";
        }
    }

    record ChangePasswordRequest(String currentPassword, String newPassword) {

        @Override
        public String toString() {
            return "ChangePasswordRequest";
        }
    }

    record MeResponse(
            UUID id,
            String email,
            String name,
            List<String> roles,
            List<String> permissions,
            boolean mustChangePassword) {}

    private final SignIn signIn;
    private final Sessions sessions;
    private final ChangeOwnPassword changeOwnPassword;
    private final Accounts accounts;
    private final MeterRegistry meters;

    AuthController(
            SignIn signIn,
            Sessions sessions,
            ChangeOwnPassword changeOwnPassword,
            Accounts accounts,
            MeterRegistry meters) {
        this.signIn = signIn;
        this.sessions = sessions;
        this.changeOwnPassword = changeOwnPassword;
        this.accounts = accounts;
        this.meters = meters;
    }

    @PostMapping("/sign-in")
    @PublicEndpoint
    ResponseEntity<Void> signIn(@RequestBody SignInRequest request) {
        var result = signIn.handle(request.email(), request.password());
        var succeeded = result instanceof Result.Ok;
        meters.counter("erp.sign_in", "result", succeeded ? "success" : "refused").increment();
        if (!succeeded) {
            // Without the e-mail: people sometimes type a password in its place.
            log.info("Sign-in refused");
        }
        // The key leaves the server only here, in a cookie that scripts cannot read.
        return Problems.respond(
                result,
                key ->
                        ResponseEntity.noContent()
                                .header(HttpHeaders.SET_COOKIE, SessionCookie.with(key).toString())
                                .build());
    }

    @PostMapping("/sign-out")
    @SignedIn
    ResponseEntity<Void> signOut(HttpServletRequest request) {
        SessionCookie.read(request).ifPresent(sessions::end);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, SessionCookie.expired().toString())
                .build();
    }

    @GetMapping("/me")
    @SignedIn
    MeResponse me() {
        var actor = Actor.current();
        var account = accounts.find(actor.id()).orElseThrow();
        return new MeResponse(
                account.id(),
                account.email(),
                account.name(),
                account.roles().stream().map(Role::code).sorted().toList(),
                actor.permissions().stream().map(Permission::code).sorted().toList(),
                account.mustChangePassword());
    }

    @PutMapping("/password")
    @SignedIn
    ResponseEntity<Void> changePassword(
            @RequestBody ChangePasswordRequest body, HttpServletRequest request) {
        var result =
                changeOwnPassword.handle(
                        body.currentPassword(),
                        body.newPassword(),
                        SessionCookie.read(request).orElseThrow());
        return Problems.respond(result, _ -> ResponseEntity.noContent().build());
    }
}
