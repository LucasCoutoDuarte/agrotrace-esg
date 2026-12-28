package br.com.agrotrace.fiscal.nfe;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("agrotrace.nfe")
public record NfeProperties(
        @Pattern(regexp = "sandbox|government", message = "deve ser sandbox ou government") String mode,
        String apiUrl,
        String apiToken,
        Duration timeout,
        @Min(1) int maxAttempts,
        Duration retryDelay,
        @Min(1) int circuitFailureThreshold,
        Duration circuitOpenDuration) {
}
