package mx.nutrisaas.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Alta de un consultorio con su nutriólogo responsable")
public record RegistroRequest(
        @Schema(example = "NutriSalud") @NotBlank(message = "El nombre del consultorio es obligatorio") @Size(max = 150, message = "El nombre del consultorio no puede pasar de 150 caracteres") String consultorio,
        @Schema(example = "Laura") @NotBlank(message = "El nombre es obligatorio") @Size(max = 100, message = "El nombre no puede pasar de 100 caracteres") String nombre,
        @Schema(example = "Méndez") @NotBlank(message = "El primer apellido es obligatorio") @Size(max = 100, message = "El apellido no puede pasar de 100 caracteres") String primerApellido,
        @Schema(example = "Ruiz") @Size(max = 100, message = "El apellido no puede pasar de 100 caracteres") String segundoApellido,
        @Schema(example = "laura@nutrisalud.mx") @NotBlank(message = "El correo es obligatorio") @Email(message = "El correo no es válido") @Size(max = 150, message = "El correo no puede pasar de 150 caracteres") String email,
        @Schema(description = "Mínimo 10 caracteres", example = "una-contrasena-larga") @NotBlank(message = "La contraseña es obligatoria") @Size(min = 10, max = 100, message = "La contraseña debe tener entre 10 y 100 caracteres") String password) {}
