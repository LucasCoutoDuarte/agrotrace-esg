package br.com.agrotrace.contracts;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Vínculo declarado com a NF-e. A situação fiscal chega depois, em {@link FiscalInvoiceValidated}. */
public record FiscalInvoiceLinked(
        @NotNull @Pattern(regexp = "\\d{44}", message = "deve conter 44 dígitos") String accessKey)
        implements LotEventPayload {
}
