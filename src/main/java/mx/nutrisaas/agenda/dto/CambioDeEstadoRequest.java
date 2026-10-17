package mx.nutrisaas.agenda.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Cambio de estado de una cita")
public record CambioDeEstadoRequest(
        @Schema(description = "CONFIRMADA, CANCELADA o NO_ASISTIO", example = "CONFIRMADA") @NotNull(message = "El estado es obligatorio") CambioDeEstado estado) {}
