package erp.shared.application;

import erp.shared.domain.Permission;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The person who performs the current operation. Visible only inside {@link #callAs}, so it cannot
 * leak to another request. A plain new thread does not see it either.
 */
public record Actor(UUID id, Set<Permission> permissions) {

    /**
     * The account from a migration, for work that no person asked for. Nobody can sign in to it.
     */
    public static final Actor SYSTEM =
            new Actor(UUID.fromString("00000000-0000-7000-8000-000000000001"), Set.of());

    private static final ScopedValue<Actor> CURRENT = ScopedValue.newInstance();

    public Actor {
        Objects.requireNonNull(id);
        permissions = Set.copyOf(permissions);
    }

    public static <R, X extends Throwable> R callAs(Actor actor, ScopedValue.CallableOp<R, X> work)
            throws X {
        return ScopedValue.where(CURRENT, actor).call(work);
    }

    /** Fails when there is no actor: that is a bug in the caller, not a refusal. */
    public static Actor current() {
        return CURRENT.orElseThrow(() -> new IllegalStateException("No actor in this scope"));
    }

    public boolean can(Permission permission) {
        return permissions.contains(permission);
    }
}
