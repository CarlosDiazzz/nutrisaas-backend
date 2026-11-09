package mx.nutrisaas.suscripciones.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Solicitud del nutriólogo para cambiar de plan; el administrador la aplica desde su panel")
public record SolicitudCambioPlanRequest(
        @Schema(example = "3") @NotNull(message = "Elige el plan que quieres") Short planId,
        @Schema(example = "Queremos agregar a una segunda nutrióloga.")
                @Size(max = 500, message = "El comentario no puede pasar de 500 caracteres")
                String comentario) {}
