package mx.nutrisaas.invitaciones.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Correo con el que el paciente iniciará sesión en la aplicación móvil")
public record InvitacionRequest(
        @Schema(example = "ana.lopez@correo.mx")
                @NotBlank(message = "El correo es obligatorio")
                @Email(message = "El correo no es válido")
                @Size(max = 150, message = "El correo no puede pasar de 150 caracteres")
                String email) {}
