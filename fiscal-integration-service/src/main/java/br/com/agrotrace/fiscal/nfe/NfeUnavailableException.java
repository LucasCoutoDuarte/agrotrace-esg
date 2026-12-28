package br.com.agrotrace.fiscal.nfe;

public class NfeUnavailableException extends RuntimeException {

    public NfeUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
