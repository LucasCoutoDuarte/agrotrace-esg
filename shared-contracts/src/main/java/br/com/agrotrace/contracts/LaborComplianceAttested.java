package br.com.agrotrace.contracts;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record LaborComplianceAttested(
        @NotNull Boolean noChildLabor,
        @NotNull Boolean noSlaveLikeLabor,
        @NotBlank @Size(max = 200) String attestedBy,
        @NotNull @PastOrPresent LocalDate attestedOn,
        @NotNull LocalDate validUntil) implements LotEventPayload {
}
