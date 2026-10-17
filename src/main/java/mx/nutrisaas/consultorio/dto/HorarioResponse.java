package mx.nutrisaas.consultorio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalTime;

@Schema(description = "Bloque de atención de un día")
public record HorarioResponse(
        @Schema(description = "1 = lunes ... 7 = domingo", example = "1") short diaSemana,
        @Schema(type = "string", example = "09:00") LocalTime horaInicio,
        @Schema(type = "string", example = "14:00") LocalTime horaFin) {}
