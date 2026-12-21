package erp.accounts.adapter.web;

import erp.accounts.application.ChangeOwnPassword;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.SignedIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "auth")
class OwnPasswordController {

    record ChangePasswordRequest(String currentPassword, String newPassword) {

        /** A record prints all its fields, and a password must not get to a log. */
        @Override
        public String toString() {
            return "ChangePasswordRequest";
        }
    }

    private final ChangeOwnPassword changeOwnPassword;

    OwnPasswordController(ChangeOwnPassword changeOwnPassword) {
        this.changeOwnPassword = changeOwnPassword;
    }

    /** The session that changes the password stays, the other sessions of the person end. */
    @PutMapping("/password")
    @SignedIn
    @ApiResponse(responseCode = "204")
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
