package erp.accounts.adapter.web;

import erp.accounts.application.Accounts;
import erp.accounts.domain.Role;
import erp.shared.adapter.web.SignedIn;
import erp.shared.application.Actor;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "auth")
class MeController {

    record MeResponse(
            UUID id,
            String email,
            String name,
            List<String> roles,
            List<String> permissions,
            boolean mustChangePassword) {}

    private final Accounts accounts;

    MeController(Accounts accounts) {
        this.accounts = accounts;
    }

    /**
     * Permissions come from the session check of this request, the rest from the account list view.
     */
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
}
