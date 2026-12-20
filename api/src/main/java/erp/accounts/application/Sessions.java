package erp.accounts.application;

import erp.accounts.domain.Role;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Port. It works before anybody is signed in, so unlike other writes it needs no actor and no write
 * session: each method is one short transaction.
 */
public interface Sessions {

    record Candidate(UUID accountId, String passwordHash) {}

    record Session(UUID accountId, Set<Role> roles, boolean mustChangePassword) {}

    /** Empty for an unknown or blocked account and while signing in is suspended. */
    Optional<Candidate> findCandidate(String email);

    /** The fifth wrong password in a row suspends signing in for 15 minutes. */
    void wrongPassword(UUID accountId);

    /** Checks the account again, because time has passed since the candidate was found. */
    boolean open(Candidate candidate, String key);

    /** Prolongs the session. Empty when it is not valid any more. */
    Optional<Session> check(String key);

    void end(String key);
}
