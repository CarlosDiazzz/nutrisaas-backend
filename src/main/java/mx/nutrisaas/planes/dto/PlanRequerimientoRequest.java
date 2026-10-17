package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(description = "Requerimiento del plan: decisiones del nutriólogo (los hidratos se calculan)")
public record PlanRequerimientoRequest(
        @Schema(example = "Plan febrero 2027") @NotBlank(message = "El nombre es obligatorio")
                @Size(max = 120, message = "El nombre puede tener hasta 120 caracteres")
                String nombre,
        @Schema(description = "Consulta base; si no se envía se conserva la actual del plan") Long consultaId,
        @Schema(example = "MIFFLIN_ST_JEOR") @NotBlank(message = "Elige una fórmula") String formulaGeb,
        @Schema(example = "1.55") @NotNull(message = "Indica el factor de actividad") BigDecimal factorActividad,
        @Schema(example = "1600") @NotNull(message = "Indica las kcal objetivo") BigDecimal kcalObjetivo,
        @Schema(example = "20") @NotNull(message = "Indica el % de proteínas") BigDecimal proteinaPct,
        @Schema(example = "30") @NotNull(message = "Indica el % de lípidos") BigDecimal lipidosPct) {}
