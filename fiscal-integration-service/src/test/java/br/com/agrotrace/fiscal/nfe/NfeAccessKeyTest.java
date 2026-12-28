package br.com.agrotrace.fiscal.nfe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.agrotrace.fiscal.TestKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class NfeAccessKeyTest {

    /** Somas calculadas à mão: 1x2=2, 6x2=12 (resto 1), 5x2+1x3=13 (resto 2) e 1x2 na nona casa (os pesos reiniciam). */
    @ParameterizedTest
    @CsvSource({"0, 0", "1, 9", "6, 0", "15, 9", "100000000, 9", "10000000, 2"})
    void computesModulo11(String digits, int expected) {
        assertThat(NfeAccessKey.checkDigit(digits)).isEqualTo(expected);
    }

    @Test
    void acceptsValidKeys() {
        assertThat(new NfeAccessKey(TestKeys.AUTHORIZED).invoiceNumber()).isEqualTo("000001231");
    }

    @Test
    void rejectsEveryOtherCheckDigit() {
        String body = TestKeys.AUTHORIZED.substring(0, 43);
        char valid = TestKeys.AUTHORIZED.charAt(43);
        for (char digit = '0'; digit <= '9'; digit++) {
            if (digit != valid) {
                String key = body + digit;
                assertThatThrownBy(() -> new NfeAccessKey(key)).isInstanceOf(InvalidAccessKeyException.class);
            }
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "123", "5126021122233300018155001000001231112345678X"})
    void rejectsMalformedKeys(String key) {
        assertThatThrownBy(() -> new NfeAccessKey(key)).isInstanceOf(InvalidAccessKeyException.class);
    }
}
