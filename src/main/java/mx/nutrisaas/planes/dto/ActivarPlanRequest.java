package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ActivarPlanRequest(
        @Schema(description = "Primer día en que rige el plan", example = "2027-02-16")
                @NotNull(message = "Indica desde cuándo rige el plan")
                LocalDate desde) {}
