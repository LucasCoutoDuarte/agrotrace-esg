package br.com.agrotrace.contracts;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record SoilManagementRecorded(
        @NotBlank @Size(max = 200) String technique,
        @Size(max = 500) String inputsUsed,
        @NotNull @PastOrPresent LocalDate performedOn) implements LotEventPayload {
}
