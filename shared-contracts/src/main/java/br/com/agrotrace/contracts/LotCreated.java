package br.com.agrotrace.contracts;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param carCode número de inscrição no Cadastro Ambiental Rural (UF-IBGE-hash) */
public record LotCreated(
        @NotBlank @Size(max = 200) String propertyName,
        @NotNull @Pattern(regexp = "[A-Z]{2}-\\d{7}-[0-9A-F]{32}", message = "deve seguir o formato UF-1234567-32 caracteres hexadecimais")
        String carCode,
        @NotBlank @Size(max = 80) String crop,
        @NotBlank @Size(max = 20) String season) implements LotEventPayload {
}
