package mx.nutrisaas.nutriologo.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Nutriólogo del consultorio, para el selector de la agenda")
public record NutriologoResumenResponse(
        @Schema(description = "Id del usuario", example = "7") Long id,
        @Schema(example = "Laura Méndez Ruiz") String nombreCompleto) {}
