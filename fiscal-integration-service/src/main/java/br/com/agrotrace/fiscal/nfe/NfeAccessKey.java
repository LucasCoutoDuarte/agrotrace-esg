package br.com.agrotrace.fiscal.nfe;

/** Chave de acesso da NF-e: 44 dígitos, sendo o último o verificador módulo 11. */
public record NfeAccessKey(String value) {

    private static final int LENGTH = 44;

    public NfeAccessKey {
        if (value == null || !value.matches("[0-9]{44}")) {
            throw new InvalidAccessKeyException("A chave de acesso deve conter 44 dígitos");
        }
        int expected = checkDigit(value.substring(0, LENGTH - 1));
        if (value.charAt(LENGTH - 1) - '0' != expected) {
            throw new InvalidAccessKeyException("Dígito verificador da chave de acesso inválido");
        }
    }

    /** Pesos de 2 a 9, da direita para a esquerda. Resto 0 ou 1 resulta em dígito 0. */
    static int checkDigit(String first43Digits) {
        int sum = 0;
        int weight = 2;
        for (int i = first43Digits.length() - 1; i >= 0; i--) {
            sum += (first43Digits.charAt(i) - '0') * weight;
            weight = weight == 9 ? 2 : weight + 1;
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    /** Número da nota (nNF), posições 26 a 34 da chave. */
    String invoiceNumber() {
        return value.substring(25, 34);
    }
}
