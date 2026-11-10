package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Suspender un consultorio exige un motivo; queda en la bitácora de administración")
public record SuspenderRequest(
        @Schema(example = "Falta de pago") @NotBlank(message = "El motivo es obligatorio") @Size(max = 255, message = "El motivo no puede pasar de 255 caracteres") String motivo) {}
