package br.com.agrotrace.contracts;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.util.RawValue;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.TreeSet;

/**
 * JSON canônico: chaves ordenadas, sem espaços e números sem zeros à direita ou expoente.
 *
 * <p>O JSONB do PostgreSQL não preserva a ordem das chaves nem a formatação do texto original. Como o hash é
 * recalculado a partir do que foi lido do banco, ele precisa depender do conteúdo e nunca da formatação.
 */
public final class ContractJson {

    private static final int MAX_NUMBER_SCALE = 100;

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private ContractJson() {
    }

    public static String canonical(Object value) {
        return write(canonicalNode(MAPPER.valueToTree(value)));
    }

    public static String canonicalize(String json) {
        return write(canonicalNode(read(json, JsonNode.class)));
    }

    public static <T> T read(String json, Class<T> type) {
        try {
            return MAPPER.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("JSON incompatível com " + type.getSimpleName(), e);
        }
    }

    private static String write(JsonNode node) {
        try {
            return MAPPER.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar JSON canônico", e);
        }
    }

    private static JsonNode canonicalNode(JsonNode node) {
        JsonNodeFactory factory = JsonNodeFactory.instance;
        if (node.isObject()) {
            TreeSet<String> names = new TreeSet<>();
            node.fieldNames().forEachRemaining(names::add);
            ObjectNode sorted = factory.objectNode();
            names.forEach(name -> sorted.set(name, canonicalNode(node.get(name))));
            return sorted;
        }
        if (node.isArray()) {
            ArrayNode array = factory.arrayNode();
            node.forEach(item -> array.add(canonicalNode(item)));
            return array;
        }
        if (node.isNumber()) {
            BigDecimal value = node.decimalValue().stripTrailingZeros();
            // Sem isto, "1e999999999" viraria um texto de quase 1 GB.
            if (Math.abs((long) value.scale()) > MAX_NUMBER_SCALE) {
                throw new IllegalArgumentException("Número fora da faixa aceita");
            }
            return factory.rawValueNode(new RawValue(value.toPlainString()));
        }
        if (node.isTextual()) {
            requireStorableText(node.textValue());
        }
        return node;
    }

    /** O JSONB recusa NUL e surrogates isolados; rejeitar aqui evita um erro 500 vindo do banco. */
    private static void requireStorableText(String text) {
        if (text.indexOf('\0') >= 0 || !StandardCharsets.UTF_8.newEncoder().canEncode(text)) {
            throw new UnstorableTextException();
        }
    }
}
