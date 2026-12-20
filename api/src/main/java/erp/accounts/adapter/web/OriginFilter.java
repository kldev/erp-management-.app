package erp.accounts.adapter.web;

import erp.shared.application.RefusedException;
import erp.shared.domain.GeneralErrors;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Lets in changes only from our own pages. SameSite alone would trust every subdomain of the site.
 */
class OriginFilter extends OncePerRequestFilter {

    private static final Set<String> READING = Set.of("GET", "HEAD", "OPTIONS");

    private final String publicOrigin;
    private final HandlerExceptionResolver problems;

    OriginFilter(String publicOrigin, HandlerExceptionResolver problems) {
        this.publicOrigin = publicOrigin;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (READING.contains(request.getMethod()) || isOurs(request)) {
            chain.doFilter(request, response);
        } else {
            problems.resolveException(
                    request, response, null, new RefusedException(GeneralErrors.FOREIGN_ORIGIN));
        }
    }

    /** Browsers do not send Sec-Fetch-Site over plain HTTP, except to localhost. */
    private boolean isOurs(HttpServletRequest request) {
        var site = request.getHeader("Sec-Fetch-Site");
        return site != null
                ? site.equals("same-origin")
                : publicOrigin.equals(request.getHeader("Origin"));
    }
}
