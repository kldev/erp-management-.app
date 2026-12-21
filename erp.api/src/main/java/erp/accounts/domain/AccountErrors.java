package erp.accounts.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

/** Texts are codes of single fields, refusals answer for the whole request. */
public final class AccountErrors {

    public static final String ROLE_REQUIRED = "account.role_required";
    public static final String UNKNOWN_ROLE = "account.unknown_role";
    public static final String WEAK_PASSWORD = "account.weak_password";
    public static final String WRONG_CURRENT_PASSWORD = "account.wrong_current_password";

    public static final Refusal INVALID_CREDENTIALS =
            Refusal.of("account.invalid_credentials", RefusalKind.NOT_SIGNED_IN);
    public static final Refusal OWN_ROLES = Refusal.of("account.own_roles", RefusalKind.FORBIDDEN);
    public static final Refusal OWN_STATUS =
            Refusal.of("account.own_status", RefusalKind.FORBIDDEN);
    public static final Refusal OWN_PASSWORD =
            Refusal.of("account.own_password", RefusalKind.FORBIDDEN);
    public static final Refusal PASSWORD_CHANGE_REQUIRED =
            Refusal.of("account.password_change_required", RefusalKind.FORBIDDEN);
    public static final Refusal EMAIL_TAKEN =
            Refusal.of("account.email_taken", RefusalKind.CONFLICT);
    public static final Refusal LAST_ADMINISTRATOR =
            Refusal.of("account.last_administrator", RefusalKind.CONFLICT);

    private AccountErrors() {}
}
