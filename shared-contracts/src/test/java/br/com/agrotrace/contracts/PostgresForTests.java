package br.com.agrotrace.contracts;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * PostgreSQL real para os testes de migration. Usa o servidor de {@code TEST_POSTGRES_URL} quando informado e, sem
 * ele, um container Testcontainers. Sem nenhum dos dois, os testes marcados com {@code @EnabledIf} são ignorados.
 */
public final class PostgresForTests {

    private static final String EXTERNAL_URL = System.getenv("TEST_POSTGRES_URL");
    private static final long DOCKER_TIMEOUT_SECONDS = 20;
    private static PostgreSQLContainer<?> container;
    private static Boolean dockerAvailable;

    private PostgresForTests() {
    }

    public static synchronized boolean isAvailable() {
        if (EXTERNAL_URL != null) {
            return true;
        }
        if (dockerAvailable == null) {
            dockerAvailable = detectDocker();
        }
        return dockerAvailable;
    }

    /**
     * Com o Docker Desktop aberto e o engine parado, o named pipe aceita a conexão e nunca responde. A detecção do
     * Testcontainers não tem limite de tempo nesse caso e travaria o build.
     */
    private static boolean detectDocker() {
        return CompletableFuture.supplyAsync(() -> DockerClientFactory.instance().isDockerAvailable())
                .completeOnTimeout(false, DOCKER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .join();
    }

    /** Aponta datasource e Flyway para um schema novo, isolando uma execução da outra. */
    public static synchronized void register(DynamicPropertyRegistry registry) {
        String schema = "test_" + UUID.randomUUID().toString().replace("-", "");
        String url;
        String user;
        String password;
        if (EXTERNAL_URL != null) {
            url = EXTERNAL_URL;
            user = System.getenv("TEST_POSTGRES_USER");
            password = System.getenv("TEST_POSTGRES_PASSWORD");
        } else {
            if (container == null) {
                container = new PostgreSQLContainer<>("postgres:16-alpine");
                container.start();
            }
            url = container.getJdbcUrl();
            user = container.getUsername();
            password = container.getPassword();
        }
        String schemaUrl = url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema;
        registry.add("spring.datasource.url", () -> schemaUrl);
        registry.add("spring.datasource.username", () -> user);
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.flyway.default-schema", () -> schema);
    }
}
