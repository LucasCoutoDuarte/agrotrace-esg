package br.com.agrotrace.contracts;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ConservationPracticeRecorded(
        @NotBlank @Size(max = 200) String practice,
        @NotNull @Positive @Digits(integer = 9, fraction = 4) BigDecimal areaHectares,
        @NotNull @PastOrPresent LocalDate performedOn) implements LotEventPayload {
}
