package br.com.agrotrace.traceability.api;

import br.com.agrotrace.contracts.LotEventPayload;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Converte o payload no record do tipo informado, recusando campos desconhecidos em vez de descartá-los. */
@Component
public class EventPayloadReader {

    private final ObjectMapper objectMapper;
    private final Validator validator;

    public EventPayloadReader(ObjectMapper objectMapper, Validator validator) {
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    public LotEventPayload read(String eventType, JsonNode json) {
        Class<? extends LotEventPayload> type = LotEventPayload.TYPES.get(eventType);
        if (type == null) {
            throw new InvalidEventException("eventType desconhecido. Valores aceitos: "
                    + LotEventPayload.TYPES.keySet().stream().sorted().collect(Collectors.joining(", ")));
        }
        LotEventPayload payload = convert(json, type);
        Set<ConstraintViolation<LotEventPayload>> violations = validator.validate(payload);
        if (!violations.isEmpty()) {
            throw new InvalidEventException(violations.stream()
                    .map(violation -> "payload." + violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; ")));
        }
        return payload;
    }

    private LotEventPayload convert(JsonNode json, Class<? extends LotEventPayload> type) {
        if (!json.isObject()) {
            throw new InvalidEventException("payload deve ser um objeto JSON");
        }
        try {
            return objectMapper.readerFor(type).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(json);
        } catch (IOException e) {
            throw new InvalidEventException("payload incompatível com " + type.getSimpleName());
        }
    }
}
