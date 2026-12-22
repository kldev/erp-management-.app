package erp.shared.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestLimitFilterTest {

    private static final FilterChain ANSWER = (_, response) -> response.getWriter().write("done");

    private final RequestLimitFilter filter = new RequestLimitFilter(1);

    @Test
    void refusesARequestAboveTheLimitUntilAnotherOneEnds() throws Exception {
        var refused = new MockHttpServletResponse[1];
        var first = call("/api/orders", (_, _) -> refused[0] = call("/api/orders", ANSWER));

        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(refused[0].getStatus()).isEqualTo(503);
        assertThat(refused[0].getHeader("Retry-After")).isEqualTo("1");
        assertThat(refused[0].getContentType()).startsWith("application/problem+json");
        assertThat(refused[0].getContentAsString())
                .isEqualTo("{\"title\":\"Service Unavailable\",\"status\":503}");

        assertThat(call("/api/orders", ANSWER).getContentAsString()).isEqualTo("done");
    }

    @Test
    void aFailedRequestGivesItsPlaceBack() throws Exception {
        assertThatThrownBy(() ->
                        call(
                                "/api/orders",
                                (_, _) -> {
                                    throw new ServletException("failed");
                                }))
                .isInstanceOf(ServletException.class);

        assertThat(call("/api/orders", ANSWER).getStatus()).isEqualTo(200);
    }

    @Test
    void healthChecksGetAnAnswerAlsoInACrowd() throws Exception {
        var health = new MockHttpServletResponse[1];
        call("/api/orders", (_, _) -> health[0] = call("/actuator/health/readiness", ANSWER));

        assertThat(health[0].getContentAsString()).isEqualTo("done");
    }

    private MockHttpServletResponse call(String path, FilterChain chain)
            throws ServletException, java.io.IOException {
        var response = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("GET", path), response, chain);
        return response;
    }
}
