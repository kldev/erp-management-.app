package erp.accounts.adapter.web;

import erp.accounts.application.CreateAccount;
import erp.shared.adapter.web.Changes.CreatedResponse;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "accounts")
class CreateAccountController {

    record CreateAccountRequest(
            String email, String name, List<String> roles, String temporaryPassword) {

        /** A record prints all its fields, and a password must not get to a log. */
        @Override
        public String toString() {
            return "CreateAccountRequest";
        }
    }

    private final CreateAccount createAccount;

    CreateAccountController(CreateAccount createAccount) {
        this.createAccount = createAccount;
    }

    @PostMapping
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    ResponseEntity<CreatedResponse> createAccount(@RequestBody CreateAccountRequest request) {
        return Problems.respond(
                createAccount.handle(
                        request.email(),
                        request.name(),
                        request.roles(),
                        request.temporaryPassword()),
                id ->
                        ResponseEntity.created(URI.create("/api/accounts/" + id))
                                .body(new CreatedResponse(id, 1)));
    }
}
