package br.com.agrotrace.contracts;

/** Texto com NUL ou surrogate isolado, que o JSONB do PostgreSQL recusa. */
public class UnstorableTextException extends IllegalArgumentException {

    public UnstorableTextException() {
        super("Texto contém caractere não representável em JSONB");
    }
}
