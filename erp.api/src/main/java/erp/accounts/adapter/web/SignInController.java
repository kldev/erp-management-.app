package erp.accounts.adapter.web;

import erp.accounts.application.Sessions;
import erp.accounts.application.SignIn;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.PublicEndpoint;
import erp.shared.adapter.web.SignedIn;
import erp.shared.domain.Result;
import io.micrometer.core.instrument.MeterRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "auth")
class SignInController {

    private static final Logger log = LoggerFactory.getLogger(SignInController.class);

    record SignInRequest(
            @Schema(description = "E-mail of the account") String email,
            @Schema(description = "Password") String password) {

        /** A record prints all its fields, and a password must not get to a log. */
        @Override
        public String toString() {
            return "SignInRequest";
        }
    }

    private final SignIn signIn;
    private final Sessions sessions;
    private final MeterRegistry meters;

    SignInController(SignIn signIn, Sessions sessions, MeterRegistry meters) {
        this.signIn = signIn;
        this.sessions = sessions;
        this.meters = meters;
    }

    @PostMapping("/sign-in")
    @PublicEndpoint
    @ApiResponse(responseCode = "204")
    @Operation(
            summary = "Sign in",
            description =
                    "Sets the session cookie. An unknown e-mail, a wrong password, a blocked account and a pause after five wrong passwords give the same answer.")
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
    @SignedIn(alsoWithTemporaryPassword = true)
    @ApiResponse(responseCode = "204")
    @Operation(summary = "Sign out", description = "Ends the session and removes the cookie.")
    ResponseEntity<Void> signOut(HttpServletRequest request) {
        SessionCookie.read(request).ifPresent(sessions::end);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, SessionCookie.expired().toString())
                .build();
    }
}
