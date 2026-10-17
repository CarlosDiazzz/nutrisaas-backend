package mx.nutrisaas.consultorio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

@Schema(description = "Bloque de atención de un día")
public record HorarioRequest(
        @Schema(description = "1 = lunes ... 7 = domingo", example = "1") @NotNull(message = "El día es obligatorio") @Min(value = 1, message = "El día debe estar entre 1 y 7") @Max(value = 7, message = "El día debe estar entre 1 y 7") Short diaSemana,
        @Schema(type = "string", example = "09:00") @NotNull(message = "La hora de inicio es obligatoria") LocalTime horaInicio,
        @Schema(type = "string", example = "14:00") @NotNull(message = "La hora de fin es obligatoria") LocalTime horaFin) {}
