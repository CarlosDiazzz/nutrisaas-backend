package mx.nutrisaas.calculos.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Datos para calcular el requerimiento de un paciente. No guarda nada.")
public record RequerimientoRequest(
        @Schema(example = "12") @NotNull(message = "Elige un paciente") Long pacienteId,
        @Schema(description = "Consulta cuya medición se usa; sin ella, la más reciente", example = "40") Long consultaId,
        @Schema(description = "HARRIS_BENEDICT, HARRIS_BENEDICT_REVISADA o MIFFLIN_ST_JEOR; por defecto MIFFLIN_ST_JEOR", example = "MIFFLIN_ST_JEOR")
                String formulaGeb,
        @Schema(description = "Factor de actividad 1.00–2.50; sin él se usa el sugerido por el nivel del expediente", example = "1.55")
                BigDecimal factorActividad,
        @Schema(description = "kcal objetivo (600–6000). Con él, proteinaPct y lipidosPct se calculan los macronutrientes", example = "1600")
                BigDecimal kcalObjetivo,
        @Schema(example = "20") BigDecimal proteinaPct,
        @Schema(example = "30") BigDecimal lipidosPct) {}
