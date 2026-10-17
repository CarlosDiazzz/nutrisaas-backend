package mx.nutrisaas.agenda.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import mx.nutrisaas.agenda.domain.EstadoCita;

@Schema(description = "Cita de la agenda. Las horas van en UTC; el cliente las muestra en la zona del consultorio.")
public record CitaResponse(
        @Schema(example = "42") Long id,
        @Schema(example = "15") Long pacienteId,
        @Schema(example = "Jorge Santiago Cruz") String pacienteNombre,
        @Schema(example = "7") Long nutriologoId,
        @Schema(example = "2027-02-15T16:00:00Z") Instant inicio,
        @Schema(example = "2027-02-15T16:45:00Z") Instant fin,
        @Schema(example = "PROGRAMADA") EstadoCita estado,
        @Schema(example = "Primera consulta") String motivo,
        @Schema(description = "Si ya se envió el recordatorio por correo") boolean recordatorioEnviado) {}
