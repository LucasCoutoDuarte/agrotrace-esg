package br.com.agrotrace.fiscal.nfe;

import br.com.agrotrace.contracts.NfeStatus;
import java.net.URI;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Consulta a NF-e por HTTP em {@code GET {NFE_API_URL}/nfe/{chave}}. Falhas de rede e respostas 5xx são repetidas;
 * respostas 4xx não, porque repetir a mesma requisição não mudaria o resultado.
 */
@Component
@ConditionalOnProperty(name = "agrotrace.nfe.mode", havingValue = "government")
public class NfeGovernmentClient implements NfeGateway {

    private final RestClient http;
    private final NfeProperties properties;
    private final CircuitBreaker circuit;

    public NfeGovernmentClient(RestClient.Builder builder, NfeProperties properties, Clock clock) {
        Assert.hasText(properties.apiUrl(), "NFE_API_URL é obrigatória com NFE_INTEGRATION_MODE=government");
        Assert.hasText(properties.apiToken(), "NFE_API_TOKEN é obrigatório com NFE_INTEGRATION_MODE=government");
        Assert.isTrue(isSecure(URI.create(properties.apiUrl())),
                "NFE_API_URL deve usar https para não expor o token; http só é aceito em localhost");
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.timeout());
        requestFactory.setReadTimeout(properties.timeout());
        this.http = builder.baseUrl(properties.apiUrl())
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiToken())
                .build();
        this.properties = properties;
        this.circuit = new CircuitBreaker(properties.circuitFailureThreshold(), properties.circuitOpenDuration(), clock);
    }

    @Override
    public NfeResult query(NfeAccessKey accessKey) {
        if (!circuit.allowsCall()) {
            throw new NfeUnavailableException("Consulta de NF-e suspensa após falhas consecutivas", null);
        }
        try {
            NfeResult result = queryWithRetry(accessKey);
            circuit.recordSuccess();
            return result;
        } catch (HttpClientErrorException.NotFound e) {
            circuit.recordSuccess();
            throw new NfeNotFoundException(accessKey.value());
        } catch (RestClientException e) {
            circuit.recordFailure();
            throw new NfeUnavailableException("Órgão autorizador de NF-e indisponível", e);
        }
    }

    private static boolean isSecure(URI url) {
        return "https".equalsIgnoreCase(url.getScheme())
                || "localhost".equals(url.getHost()) || "127.0.0.1".equals(url.getHost());
    }

    private NfeResult queryWithRetry(NfeAccessKey accessKey) {
        for (int attempt = 1; ; attempt++) {
            try {
                return queryOnce(accessKey);
            } catch (HttpClientErrorException e) {
                throw e;
            } catch (RestClientException e) {
                if (attempt >= properties.maxAttempts()) {
                    throw e;
                }
                pause(e);
            }
        }
    }

    private NfeResult queryOnce(NfeAccessKey accessKey) {
        GovernmentResponse response = http.get().uri("/nfe/{key}", accessKey.value()).retrieve()
                .body(GovernmentResponse.class);
        if (response == null || response.status() == null) {
            throw new RestClientException("Resposta sem a situação da NF-e");
        }
        return new NfeResult(response.status(), response.protocol(), Source.GOVERNMENT);
    }

    private void pause(RestClientException cause) {
        try {
            Thread.sleep(properties.retryDelay());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw cause;
        }
    }

    private record GovernmentResponse(NfeStatus status, String protocol) {
    }
}
