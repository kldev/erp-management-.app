package erp.shared.adapter.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses requests above a limit at once. Each request has its own virtual thread, so without this
 * a crowd waiting for the database would grow until there is no memory left.
 */
@Component
// Before the session is checked, which already needs the database.
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLimitFilter.class);

    private static final long QUIET_NANOS = Duration.ofSeconds(10).toNanos();

    private final int limit;
    private final Semaphore places;
    private final AtomicLong lastLogged = new AtomicLong(System.nanoTime() - QUIET_NANOS);

    RequestLimitFilter(@Value("${erp.requests-at-once}") int limit) {
        this.limit = limit;
        this.places = new Semaphore(limit);
    }

    /** Health checks always get an answer, or a busy program would look like a broken one. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!places.tryAcquire()) {
            refuse(response);
            return;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            places.release();
        }
    }

    /** The same answer as when the database has no time, without a code, because it is no rule. */
    private void refuse(HttpServletResponse response) throws IOException {
        // One line now and then, because a crowd would fill the log.
        var last = lastLogged.get();
        var now = System.nanoTime();
        if (now - last >= QUIET_NANOS && lastLogged.compareAndSet(last, now)) {
            log.warn("More than {} requests at once, refusing the rest", limit);
        }
        response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, "1");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"title\":\"Service Unavailable\",\"status\":503}");
    }
}
