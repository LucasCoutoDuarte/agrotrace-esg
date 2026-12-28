package br.com.agrotrace.contracts;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

public record HarvestRecorded(
        @NotNull @Positive @Digits(integer = 12, fraction = 3) BigDecimal quantityKg,
        @NotNull @PastOrPresent LocalDate harvestedOn) implements LotEventPayload {
}
