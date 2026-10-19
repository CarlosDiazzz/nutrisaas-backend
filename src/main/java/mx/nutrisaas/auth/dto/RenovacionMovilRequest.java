package mx.nutrisaas.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Token de renovación de la sesión móvil")
public record RenovacionMovilRequest(
        @Schema(description = "Token que devolvió el inicio de sesión o la renovación anterior")
                @NotBlank(message = "El token de renovación es obligatorio")
                String refreshToken) {}
