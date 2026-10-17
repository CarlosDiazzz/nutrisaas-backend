package mx.nutrisaas.paciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Renglón del listado de pacientes")
public record PacienteResumenResponse(
        @Schema(example = "15") Long id,
        @Schema(example = "Jorge Santiago Cruz") String nombreCompleto,
        @Schema(example = "42") int edad,
        @Schema(example = "M") String sexo,
        @Schema(example = "9512345678") String telefono,
        @Schema(description = "Fecha de la última consulta; nula si aún no tiene") Instant ultimaConsulta,
        @Schema(example = "true") boolean activo) {}
