package br.com.agrotrace.fiscal.nfe;

public class NfeNotFoundException extends RuntimeException {

    public NfeNotFoundException(String accessKey) {
        super("NF-e não encontrada: " + accessKey);
    }
}
