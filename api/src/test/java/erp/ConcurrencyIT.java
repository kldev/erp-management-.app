package erp;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class ConcurrencyIT extends DatabaseSupport {

    @Test
    void stockIsNeverOversold() throws Exception {
        addStock("chair", 10);

        var responses =
                together(
                        IntStream.range(0, 20)
                                .<Callable<HttpResponse<String>>>mapToObj(
                                        _ -> () -> issue(line("chair")))
                                .toList());

        assertThat(responses).filteredOn(r -> r.statusCode() == 204).hasSize(10);
        assertThat(responses)
                .filteredOn(r -> r.statusCode() == 409)
                .hasSize(10)
                .allSatisfy(r -> assertThat(r.body()).contains("probe.not_enough"));
        assertThat(stockOf("chair")).isZero();
    }

    @RepeatedTest(10)
    void oneOfTwoChangesOfTheSameVersionWins() throws Exception {
        var id = addDocument("D-0", "draft");

        var responses =
                together(
                        List.<Callable<HttpResponse<String>>>of(
                                () -> post("/probe/documents/" + id + "/rename", rename("D-1")),
                                () -> post("/probe/documents/" + id + "/rename", rename("D-2"))));

        assertThat(responses).extracting(HttpResponse::statusCode).containsOnlyOnce(200, 409);
        assertThat(responses)
                .filteredOn(r -> r.statusCode() == 409)
                .allSatisfy(r -> assertThat(r.body()).contains("general.stale_version"));
    }

    @Test
    void linesInOppositeOrderDoNotDeadlock() throws Exception {
        addStock("chair", 100);
        addStock("table", 100);

        var responses =
                together(
                        IntStream.range(0, 40)
                                .<Callable<HttpResponse<String>>>mapToObj(i ->
                                        () ->
                                                i % 2 == 0
                                                        ? issue(line("chair") + "," + line("table"))
                                                        : issue(
                                                                line("table")
                                                                        + ","
                                                                        + line("chair")))
                                .toList());

        assertThat(responses).allSatisfy(r -> assertThat(r.statusCode()).isEqualTo(204));
        assertThat(stockOf("chair")).isEqualTo(60);
        assertThat(stockOf("table")).isEqualTo(60);
    }

    private static String line(String product) {
        return "{\"product\":\"" + product + "\",\"quantity\":1}";
    }

    private static String rename(String number) {
        return "{\"version\":1,\"number\":\"" + number + "\"}";
    }

    private HttpResponse<String> issue(String lines) throws Exception {
        return post("/probe/stock/issue", "{\"lines\":[" + lines + "]}");
    }

    /** Starts all the calls at the same moment. */
    private static <T> List<T> together(List<Callable<T>> calls) throws Exception {
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = new ArrayList<Future<T>>();
            for (var call : calls) {
                futures.add(
                        executor.submit(() -> {
                            start.await();
                            return call.call();
                        }));
            }
            start.countDown();
            var results = new ArrayList<T>();
            for (var future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }
}
