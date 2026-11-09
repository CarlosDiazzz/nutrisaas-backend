package mx.nutrisaas.invitaciones.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Estado de la cuenta móvil del paciente")
public record InvitacionResponse(
        @Schema(example = "PENDIENTE") EstadoCuentaMovil estado,
        @Schema(description = "Correo de la cuenta (si está activa) o de la invitación (si está pendiente o vencida)", example = "ana.lopez@correo.mx")
                String email,
        @Schema(description = "Cuándo vence la invitación pendiente o venció la vencida", example = "2027-03-22T16:00:00Z")
                Instant venceEn,
        @Schema(description = "Correo de contacto del paciente, para proponerlo al invitar", example = "ana.lopez@correo.mx")
                String emailSugerido) {}
