package erp.testing;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.UnaryOperator;

/** A real HTTP server that stands for a service of somebody else, so also the timeouts are real. */
public final class OutsideServer implements AutoCloseable {

    private record Answer(int status, UnaryOperator<String> body, Duration delay) {}

    private final HttpServer server;
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private final List<String> bodies = new CopyOnWriteArrayList<>();
    private volatile Answer answer = new Answer(500, _ -> "", Duration.ZERO);

    public OutsideServer() {
        try {
            server =
                    HttpServer.create(
                            new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext(
                "/",
                exchange -> {
                    try (exchange) {
                        requests.add(exchange.getRequestURI().toString());
                        var question =
                                new String(
                                        exchange.getRequestBody().readAllBytes(),
                                        StandardCharsets.UTF_8);
                        bodies.add(question);
                        var now = answer;
                        Thread.sleep(now.delay());
                        var body = now.body().apply(question).getBytes(StandardCharsets.UTF_8);
                        exchange.getResponseHeaders().set("Content-Type", "application/json");
                        exchange.sendResponseHeaders(
                                now.status(), body.length == 0 ? -1 : body.length);
                        exchange.getResponseBody().write(body);
                    } catch (InterruptedException e) {
                        throw new IOException(e);
                    }
                });
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public void answer(int status, String body) {
        answer = new Answer(status, _ -> body, Duration.ZERO);
    }

    public void answerAfter(Duration delay, String body) {
        answer = new Answer(200, _ -> body, delay);
    }

    /** The answer depends on the body of the request. */
    public void answerTo(Duration delay, UnaryOperator<String> body) {
        answer = new Answer(200, body, delay);
    }

    /** Addresses, with a body or without. */
    public List<String> requests() {
        return requests;
    }

    public List<String> bodies() {
        return bodies;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
