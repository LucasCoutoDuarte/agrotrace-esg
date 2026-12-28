package br.com.agrotrace.fiscal.nfe;

import br.com.agrotrace.contracts.NfeStatus;

/** Porta para a consulta da situação de uma NF-e no órgão autorizador. */
public interface NfeGateway {

    /**
     * @throws NfeNotFoundException se o órgão não conhece a chave
     * @throws NfeUnavailableException se não foi possível obter uma resposta
     */
    NfeResult query(NfeAccessKey accessKey);

    record NfeResult(NfeStatus status, String protocol, Source source) {
    }

    enum Source {
        SANDBOX,
        GOVERNMENT
    }
}
