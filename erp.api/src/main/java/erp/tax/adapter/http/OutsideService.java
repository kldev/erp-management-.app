package erp.tax.adapter.http;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** HTTP to a service of somebody else, which never waits longer than it was told to. */
public final class OutsideService {

    public static final Duration ANSWER_LIMIT = Duration.ofSeconds(5);
    private static final Duration CONNECT_LIMIT = Duration.ofSeconds(2);

    private OutsideService() {}

    /** A wrong address stops the application, because no later try could help. */
    public static RestClient at(String setting, String url, Duration answerLimit) {
        var address = URI.create(url);
        if (address.getHost() == null || !List.of("http", "https").contains(address.getScheme())) {
            throw new IllegalStateException("Wrong " + setting + ": " + url);
        }
        var requests =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().connectTimeout(CONNECT_LIMIT).build());
        requests.setReadTimeout(answerLimit);
        return RestClient.builder().baseUrl(url).requestFactory(requests).build();
    }
}
