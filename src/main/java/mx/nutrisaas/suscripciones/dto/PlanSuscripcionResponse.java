package mx.nutrisaas.suscripciones.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Plan activo del catálogo de suscripciones")
public record PlanSuscripcionResponse(
        Short id,
        @Schema(example = "Profesional") String nombre,
        @Schema(example = "499.00") BigDecimal precioMensual,
        @Schema(description = "null = ilimitado", example = "150") Integer maxPacientes,
        @Schema(description = "null = ilimitado", example = "3") Integer maxNutriologos,
        @Schema(description = "El plan del periodo vigente del consultorio") boolean actual) {}
