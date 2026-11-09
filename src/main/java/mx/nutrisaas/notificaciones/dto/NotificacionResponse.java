package mx.nutrisaas.notificaciones.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import mx.nutrisaas.notificaciones.domain.TipoNotificacion;

@Schema(description = "Aviso de la bandeja del paciente")
public record NotificacionResponse(
        @Schema(example = "12") Long id,
        @Schema(example = "PLAN") TipoNotificacion tipo,
        @Schema(example = "Tienes un plan nuevo") String titulo,
        @Schema(example = "Laura Méndez activó tu plan «Plan febrero 2027» desde el 16/02/2027.") String mensaje,
        @Schema(description = "Id de la cita o del plan; nulo en PROGRESO", example = "39") Long referenciaId,
        @Schema(example = "false") boolean leida,
        @Schema(example = "2027-02-16T16:00:00Z") Instant creadaEn) {}
