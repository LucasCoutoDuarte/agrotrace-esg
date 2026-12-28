package br.com.agrotrace.traceability.store;

import java.util.UUID;

public class LotNotFoundException extends RuntimeException {

    public LotNotFoundException(UUID lotId) {
        super("Lote não encontrado: " + lotId);
    }
}
