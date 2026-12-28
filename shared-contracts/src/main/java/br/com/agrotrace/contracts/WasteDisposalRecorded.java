package br.com.agrotrace.contracts;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** @param receiptCode comprovante de entrega emitido pelo ponto de recebimento */
public record WasteDisposalRecorded(
        @NotBlank @Size(max = 100) String wasteType,
        @NotNull Boolean segregated,
        @NotBlank @Size(max = 200) String destination,
        @NotBlank @Size(max = 100) String receiptCode,
        @NotNull @PastOrPresent LocalDate disposedOn) implements LotEventPayload {
}
