package erp.accounts.adapter.web;

import erp.accounts.application.Sessions;
import erp.accounts.domain.RolePermissions;
import erp.shared.application.Actor;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Finds out who is calling. Roles come from the database each time, so a role taken away stops
 * working at once. Without a valid session the request goes on without a person.
 */
class SessionFilter extends OncePerRequestFilter {

    private final Sessions sessions;
    private final HandlerExceptionResolver problems;

    SessionFilter(Sessions sessions, HandlerExceptionResolver problems) {
        this.sessions = sessions;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Sessions.Session session;
        try {
            session = SessionCookie.read(request).flatMap(sessions::check).orElse(null);
        } catch (RuntimeException e) {
            // Outside controllers nobody else would turn it into a proper response.
            problems.resolveException(request, response, null, e);
            return;
        }
        if (session == null) {
            chain.doFilter(request, response);
            return;
        }

        var actor = new Actor(session.accountId(), RolePermissions.of(session.roles()));
        var person = new SignedInPerson(actor, session.mustChangePassword());
        // Two places on purpose: Spring Security decides who may enter, the actor goes to the
        // database.
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new PreAuthenticatedAuthenticationToken(person, null, List.of()));
        SecurityContextHolder.setContext(context);
        try {
            // Everything called inside sees the actor. After this block the actor is gone.
            Actor.callAs(
                    actor,
                    () -> {
                        chain.doFilter(request, response);
                        return null;
                    });
        } catch (ServletException | IOException | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }
}
