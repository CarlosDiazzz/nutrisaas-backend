package mx.nutrisaas.invitaciones.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Activación de la cuenta del paciente con el código de su invitación")
public record ActivarCuentaRequest(
        @Schema(example = "ana.lopez@correo.mx") @NotBlank(message = "El correo es obligatorio") @Email(message = "El correo no es válido") @Size(max = 150, message = "El correo no puede pasar de 150 caracteres") String email,
        @Schema(description = "Con o sin guion, en mayúsculas o minúsculas", example = "K7QM-4XTP") @NotBlank(message = "El código es obligatorio") @Size(max = 20, message = "El código no es válido") String codigo,
        @Schema(description = "Mínimo 10 caracteres", example = "una-contrasena-larga") @NotBlank(message = "La contraseña es obligatoria") @Size(min = 10, max = 100, message = "La contraseña debe tener entre 10 y 100 caracteres") String password) {}
