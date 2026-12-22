package erp.accounts.adapter.web;

import erp.accounts.application.ChangeOwnPassword;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.SignedIn;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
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

    record ChangePasswordRequest(
            @Schema(description = "Wrong ones count to the pause in signing in")
                    String currentPassword,
            @Schema(
                            description =
                                    "Different from the current one. The shortest length is a setting, the longest is 72 bytes")
                    String newPassword) {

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
    @SignedIn(alsoWithTemporaryPassword = true)
    @ApiResponse(responseCode = "204")
    @Operation(
            summary = "Change the own password",
            description = "Ends the other sessions of the person. This one stays.")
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
