package br.com.agrotrace.contracts;

import java.util.List;

/**
 * Resultado da verificação da cadeia de um lote.
 *
 * @param firstInvalidSequence posição do primeiro elo inválido, ou {@code null} se a cadeia está íntegra
 */
public record ChainVerification(boolean valid, int eventsChecked, Long firstInvalidSequence, String reason) {

    /** @param events eventos do lote em ordem crescente de sequência */
    public static ChainVerification verify(List<LotEventEnvelope> events) {
        String expectedPrevious = LotEventEnvelope.GENESIS_HASH;
        long expectedSequence = 1;
        for (LotEventEnvelope event : events) {
            if (event.sequenceNumber() != expectedSequence) {
                return broken(expectedSequence, "Evento ausente ou fora de sequência");
            }
            if (!expectedPrevious.equals(event.previousHash())) {
                return broken(expectedSequence, "previous_hash não corresponde ao evento anterior");
            }
            if (!event.computeHash().equals(event.eventHash())) {
                return broken(expectedSequence, "event_hash não corresponde ao conteúdo do evento");
            }
            expectedPrevious = event.eventHash();
            expectedSequence++;
        }
        return new ChainVerification(true, events.size(), null, null);
    }

    public static ChainVerification broken(long sequence, String reason) {
        return new ChainVerification(false, (int) sequence, sequence, reason);
    }
}
