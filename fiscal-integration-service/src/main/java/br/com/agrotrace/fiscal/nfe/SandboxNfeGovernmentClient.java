package br.com.agrotrace.fiscal.nfe;

import br.com.agrotrace.contracts.NfeStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Simula o órgão autorizador. O último dígito do número da nota define o cenário: 8 é cancelada, 9 é denegada e os
 * demais são autorizadas.
 */
@Component
@ConditionalOnProperty(name = "agrotrace.nfe.mode", havingValue = "sandbox")
public class SandboxNfeGovernmentClient implements NfeGateway {

    @Override
    public NfeResult query(NfeAccessKey accessKey) {
        NfeStatus status = switch (accessKey.invoiceNumber().charAt(8)) {
            case '8' -> NfeStatus.CANCELLED;
            case '9' -> NfeStatus.DENIED;
            default -> NfeStatus.AUTHORIZED;
        };
        return new NfeResult(status, "SANDBOX-" + accessKey.invoiceNumber(), Source.SANDBOX);
    }
}
