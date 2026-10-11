package mx.nutrisaas.paciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;

@Schema(description = "Datos de un paciente. La edad se calcula con la fecha de nacimiento.")
public record PacienteResponse(
        @Schema(example = "15") Long id,
        @Schema(example = "Jorge") String nombre,
        @Schema(example = "Santiago") String primerApellido,
        @Schema(example = "Cruz") String segundoApellido,
        @Schema(example = "Jorge Santiago Cruz") String nombreCompleto,
        @Schema(type = "string", format = "date", example = "1984-06-12") LocalDate fechaNacimiento,
        @Schema(example = "42") int edad,
        @Schema(example = "M") String sexo,
        @Schema(example = "9512345678") String telefono,
        @Schema(example = "jorge.santiago@correo.com") String emailContacto,
        @Schema(example = "true") boolean activo,
        @Schema(description = "Fecha de baja; nula si el paciente está activo") Instant fechaBaja) {}
