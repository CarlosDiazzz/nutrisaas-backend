package mx.nutrisaas.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciales de acceso")
public record LoginRequest(
        @Schema(example = "laura@nutrisalud.mx") @NotBlank(message = "El correo es obligatorio") String email,
        @Schema(example = "una-contrasena-larga") @NotBlank(message = "La contraseña es obligatoria") String password) {}
