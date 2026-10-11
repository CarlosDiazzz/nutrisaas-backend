package mx.nutrisaas.nutriologo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos editables del nutriólogo")
public record NutriologoRequest(
        @Schema(example = "Laura") @NotBlank(message = "El nombre es obligatorio") @Size(max = 100, message = "El nombre no puede pasar de 100 caracteres") String nombre,
        @Schema(example = "Méndez") @NotBlank(message = "El primer apellido es obligatorio") @Size(max = 100, message = "El apellido no puede pasar de 100 caracteres") String primerApellido,
        @Schema(example = "Ruiz") @Size(max = 100, message = "El apellido no puede pasar de 100 caracteres") String segundoApellido,
        @Schema(example = "12345678") @Pattern(regexp = "^[0-9]{7,8}$", message = "La cédula debe tener 7 u 8 dígitos") String cedulaProfesional,
        @Schema(example = "Nutrición clínica") @Size(max = 100, message = "La especialidad no puede pasar de 100 caracteres") String especialidad) {}
