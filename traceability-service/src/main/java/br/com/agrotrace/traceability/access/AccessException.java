package br.com.agrotrace.traceability.access;

import org.springframework.http.HttpStatus;

/** Recusa de login ou de operação sobre contas, com a resposta HTTP correspondente. */
public class AccessException extends RuntimeException {

    private final HttpStatus status;

    AccessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
