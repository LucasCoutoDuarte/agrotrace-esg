package br.com.agrotrace.contracts;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Evento de lote selado na cadeia SHA-256. {@code payload} é JSON canônico.
 *
 * <p>Todos os campos, exceto o próprio {@code eventHash}, entram no cálculo do hash.
 */
public record LotEventEnvelope(UUID eventId, UUID aggregateId, long sequenceNumber, String eventType,
                               int eventVersion, String payload, String actorId, Instant occurredAt,
                               String previousHash, String eventHash) {

    public static final String GENESIS_HASH = "0".repeat(64);

    /** Cria o próximo evento da cadeia. O instante é truncado para microssegundos, a precisão do PostgreSQL. */
    public static LotEventEnvelope seal(UUID eventId, UUID aggregateId, long sequenceNumber, LotEventPayload payload,
                                        String actorId, Instant occurredAt, String previousHash) {
        LotEventEnvelope unsealed = new LotEventEnvelope(eventId, aggregateId, sequenceNumber, payload.eventType(),
                LotEventPayload.EVENT_VERSION, ContractJson.canonical(payload), actorId,
                occurredAt.truncatedTo(ChronoUnit.MICROS), previousHash, null);
        return new LotEventEnvelope(eventId, aggregateId, sequenceNumber, unsealed.eventType, unsealed.eventVersion,
                unsealed.payload, actorId, unsealed.occurredAt, previousHash, unsealed.computeHash());
    }

    public LotEventPayload readPayload() {
        Class<? extends LotEventPayload> type = LotEventPayload.TYPES.get(eventType);
        if (type == null) {
            throw new IllegalArgumentException("Tipo de evento desconhecido: " + eventType);
        }
        return ContractJson.read(payload, type);
    }

    public String computeHash() {
        return sha256(ContractJson.canonical(new HashInput(eventId, aggregateId, sequenceNumber, eventType,
                eventVersion, ContractJson.canonicalize(payload), actorId, occurredAt, previousHash)));
    }

    public static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível na JVM", e);
        }
    }

    private record HashInput(UUID eventId, UUID aggregateId, long sequenceNumber, String eventType, int eventVersion,
                             String payload, String actorId, Instant occurredAt, String previousHash) {
    }
}
