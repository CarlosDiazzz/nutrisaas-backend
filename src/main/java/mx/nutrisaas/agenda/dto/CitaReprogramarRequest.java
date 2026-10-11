package mx.nutrisaas.agenda.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

@Schema(description = "Nuevo horario de una cita. Solo cambian inicio y fin.")
public record CitaReprogramarRequest(
        @Schema(example = "2027-02-16T16:00:00Z") @NotNull(message = "La hora de inicio es obligatoria") Instant inicio,
        @Schema(example = "2027-02-16T16:45:00Z") @NotNull(message = "La hora de fin es obligatoria") Instant fin) {}
