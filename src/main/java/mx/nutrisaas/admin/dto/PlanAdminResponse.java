package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public record PlanAdminResponse(
        Short id,
        @Schema(example = "Profesional") String nombre,
        @Schema(example = "499.00") BigDecimal precioMensual,
        @Schema(description = "null = ilimitado", example = "150") Integer maxPacientes,
        @Schema(description = "null = ilimitado", example = "3") Integer maxNutriologos,
        boolean activo,
        @Schema(description = "Cuántos consultorios lo tienen en su periodo vigente", example = "2") long consultorios) {}
