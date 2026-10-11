package mx.nutrisaas.agenda.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

@Schema(description = "Alta de una cita. Las horas van en UTC.")
public record CitaRequest(
        @Schema(example = "15") @NotNull(message = "El paciente es obligatorio") Long pacienteId,
        @Schema(description = "Nutriólogo de la cita; por defecto, el usuario autenticado", example = "7") Long nutriologoId,
        @Schema(example = "2027-02-15T16:15:00Z") @NotNull(message = "La hora de inicio es obligatoria") Instant inicio,
        @Schema(example = "2027-02-15T17:00:00Z") @NotNull(message = "La hora de fin es obligatoria") Instant fin,
        @Schema(example = "Seguimiento") @Size(max = 255, message = "El motivo no puede pasar de 255 caracteres") String motivo) {}
