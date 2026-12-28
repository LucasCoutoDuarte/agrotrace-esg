package br.com.agrotrace.fiscal.nfe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.agrotrace.contracts.NfeStatus;
import br.com.agrotrace.fiscal.TestKeys;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/** Exercita o cliente contra um servidor HTTP local. */
class NfeGovernmentClientTest {

    private static final NfeAccessKey KEY = new NfeAccessKey(TestKeys.AUTHORIZED);

    private final AtomicInteger calls = new AtomicInteger();
    private final Queue<Integer> statuses = new ArrayDeque<>();
    private volatile String authorization;
    private volatile String path;
    private volatile long delayMillis;
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            path = exchange.getRequestURI().getPath();
            pause();
            Integer status = statuses.poll();
            byte[] body = "{\"status\":\"AUTHORIZED\",\"protocol\":\"P-1\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status == null ? 200 : status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void queriesWithBearerToken() {
        NfeGateway.NfeResult result = client(3).query(KEY);

        assertThat(result).isEqualTo(new NfeGateway.NfeResult(NfeStatus.AUTHORIZED, "P-1", NfeGateway.Source.GOVERNMENT));
        assertThat(path).isEqualTo("/nfe/" + KEY.value());
        assertThat(authorization).isEqualTo("Bearer test-token");
    }

    @Test
    void retriesServerErrors() {
        statuses.add(503);
        statuses.add(500);

        assertThat(client(3).query(KEY).status()).isEqualTo(NfeStatus.AUTHORIZED);
        assertThat(calls).hasValue(3);
    }

    @Test
    void doesNotRetryNotFound() {
        statuses.add(404);

        assertThatThrownBy(() -> client(3).query(KEY)).isInstanceOf(NfeNotFoundException.class);
        assertThat(calls).hasValue(1);
    }

    @Test
    void treatsTimeoutAsUnavailable() {
        delayMillis = 600;

        assertThatThrownBy(() -> client(1).query(KEY)).isInstanceOf(NfeUnavailableException.class);
    }

    @Test
    void stopsCallingTheServerWhenTheCircuitOpens() {
        statuses.add(500);
        statuses.add(500);
        NfeGovernmentClient client = client(1);
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> client.query(KEY)).isInstanceOf(NfeUnavailableException.class);
        }

        assertThat(calls).hasValue(2);
    }

    @Test
    void requiresUrlAndToken() {
        NfeProperties properties = new NfeProperties("government", "", "", Duration.ofMillis(300), 1, Duration.ZERO, 2,
                Duration.ofMinutes(1));

        assertThatThrownBy(() -> new NfeGovernmentClient(RestClient.builder(), properties, Clock.systemUTC()))
                .hasMessageContaining("NFE_API_URL");
    }

    @Test
    void refusesToSendTheTokenOverPlainHttp() {
        NfeProperties properties = new NfeProperties("government", "http://nfe.example.com", "test-token",
                Duration.ofMillis(300), 1, Duration.ZERO, 2, Duration.ofMinutes(1));

        assertThatThrownBy(() -> new NfeGovernmentClient(RestClient.builder(), properties, Clock.systemUTC()))
                .hasMessageContaining("https");
    }

    private NfeGovernmentClient client(int maxAttempts) {
        String url = "http://" + server.getAddress().getAddress().getHostAddress() + ":" + server.getAddress().getPort();
        return new NfeGovernmentClient(RestClient.builder(), new NfeProperties("government", url, "test-token",
                Duration.ofMillis(300), maxAttempts, Duration.ofMillis(10), 2, Duration.ofMinutes(1)),
                Clock.systemUTC());
    }

    private void pause() {
        try {
            Thread.sleep(delayMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
