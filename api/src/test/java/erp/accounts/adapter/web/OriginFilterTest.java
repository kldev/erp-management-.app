package erp.accounts.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class OriginFilterTest {

    @ParameterizedTest
    @CsvSource({
        "GET,    cross-site,  https://evil.example, true",
        "HEAD,   ,            ,                     true",
        "POST,   same-origin, ,                     true",
        "POST,   same-origin, https://erp.example,  true",
        "POST,   same-site,   https://erp.example,  false",
        "POST,   cross-site,  https://erp.example,  false",
        "POST,   none,        ,                     false",
        "POST,   ,            https://erp.example,  true",
        "POST,   ,            https://evil.example, false",
        "POST,   ,            null,                 false",
        "POST,   ,            ,                     false",
        "PUT,    cross-site,  ,                     false",
        "DELETE, ,            ,                     false",
    })
    void letsInOnlyOurOwnChanges(String method, String site, String origin, boolean allowed)
            throws Exception {
        var request = new MockHttpServletRequest(method, "/api/accounts");
        if (site != null) {
            request.addHeader("Sec-Fetch-Site", site);
        }
        if (origin != null) {
            request.addHeader("Origin", origin);
        }
        var refused = new AtomicBoolean();
        var chain = new MockFilterChain();

        new OriginFilter(
                        "https://erp.example",
                        (_, _, _, _) -> {
                            refused.set(true);
                            return null;
                        })
                .doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest() != null).isEqualTo(allowed);
        assertThat(refused.get()).isEqualTo(!allowed);
    }
}
