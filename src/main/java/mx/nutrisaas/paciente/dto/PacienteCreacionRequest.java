package mx.nutrisaas.paciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

@Schema(description = "Alta de un paciente. Crea también su expediente vacío y su consentimiento de privacidad.")
public record PacienteCreacionRequest(
        @Schema(example = "Jorge") @NotBlank(message = "El nombre es obligatorio") @Size(max = 100, message = "El nombre no puede pasar de 100 caracteres") String nombre,
        @Schema(example = "Santiago") @NotBlank(message = "El primer apellido es obligatorio") @Size(max = 100, message = "El apellido no puede pasar de 100 caracteres") String primerApellido,
        @Schema(example = "Cruz") @Size(max = 100, message = "El apellido no puede pasar de 100 caracteres") String segundoApellido,
        @Schema(type = "string", format = "date", example = "1984-06-12") @NotNull(message = "La fecha de nacimiento es obligatoria") @Past(message = "La fecha de nacimiento debe ser anterior a hoy") LocalDate fechaNacimiento,
        @Schema(description = "Sexo biológico: F o M", example = "M") @NotBlank(message = "El sexo es obligatorio") @Pattern(regexp = "^[FM]$", message = "El sexo debe ser F o M") String sexo,
        @Schema(example = "9512345678") @Pattern(regexp = "^[0-9]{10}$", message = "El teléfono debe tener 10 dígitos") String telefono,
        @Schema(example = "jorge.santiago@correo.com") @Email(message = "El correo no es válido") @Size(max = 150, message = "El correo no puede pasar de 150 caracteres") String emailContacto,
        @Schema(description = "Debe ser true: el paciente leyó el aviso de privacidad y dio su consentimiento", example = "true")
                @AssertTrue(message = "Debes confirmar el consentimiento del paciente") boolean consentimiento) {}
