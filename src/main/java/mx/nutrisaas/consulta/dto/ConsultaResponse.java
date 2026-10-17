package mx.nutrisaas.consulta.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Consulta con su medición")
public record ConsultaResponse(
        @Schema(example = "8") Long id,
        @Schema(description = "Fecha y hora en UTC", example = "2027-02-15T16:00:00Z") Instant fecha,
        @Schema(example = "7") Long nutriologoId,
        @Schema(description = "Cita de origen, si la hubo", example = "42") Long citaId,
        @Schema(example = "Seguimiento") String motivo,
        @Schema(example = "Buena adherencia al plan.") String notas,
        MedicionResponse medicion) {}
