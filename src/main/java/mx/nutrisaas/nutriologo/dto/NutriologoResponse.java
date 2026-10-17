package mx.nutrisaas.nutriologo.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Perfil profesional del nutriólogo")
public record NutriologoResponse(
        @Schema(description = "Id del usuario", example = "7") Long id,
        @Schema(example = "Laura") String nombre,
        @Schema(example = "Méndez") String primerApellido,
        @Schema(example = "Ruiz") String segundoApellido,
        @Schema(example = "laura@nutrisalud.mx") String email,
        @Schema(example = "12345678") String cedulaProfesional,
        @Schema(example = "Nutrición clínica") String especialidad,
        @Schema(example = "true") boolean esResponsable) {}
