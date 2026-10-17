package mx.nutrisaas.calculos.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Schema(description = "Requerimiento calculado (vista previa). Kcal, gramos y porcentajes con un decimal.")
public record RequerimientoResponse(
        Long pacienteId,
        @Schema(description = "Consulta de la que salió la medición", example = "40") Long consultaId,
        Instant fechaConsulta,
        @Schema(example = "31") int edadAnios,
        @Schema(example = "68.5") BigDecimal pesoKg,
        @Schema(example = "162.0") BigDecimal tallaCm,
        ImcResponse imc,
        @Schema(example = "SEDENTARIO") String nivelActividad,
        @Schema(example = "Sedentario o actividad ligera (PAL 1.40–1.69)") String nivelActividadDescripcion,
        @Schema(description = "Factor del nivel de actividad del expediente", example = "1.55") BigDecimal factorSugerido,
        @Schema(description = "Factor con el que se calculó el GET", example = "1.55") BigDecimal factorActividad,
        @Schema(description = "El GEB de las tres fórmulas, para compararlas") List<GebPorFormula> gebPorFormula,
        @Schema(example = "MIFFLIN_ST_JEOR") String formulaGeb,
        @Schema(description = "GEB de la fórmula elegida", example = "1381.5") BigDecimal geb,
        @Schema(description = "GEB × factor de actividad", example = "2141.3") BigDecimal get,
        @Schema(description = "kcal objetivo, si se envió", example = "1600") BigDecimal kcalObjetivo,
        @Schema(description = "kcalObjetivo − GET", example = "-541.3") BigDecimal diferenciaKcal,
        @Schema(description = "Macronutrientes; nulo si no se enviaron kcal y porcentajes") MacrosResponse macros) {

    public record ImcResponse(
            @Schema(example = "26.1") BigDecimal valor,
            @Schema(example = "PREOBESIDAD") String clasificacion,
            @Schema(example = "Preobesidad") String etiqueta,
            @Schema(description = "Variante de insignia del sistema de diseño", example = "aviso") String variante) {}

    public record GebPorFormula(
            @Schema(example = "HARRIS_BENEDICT_REVISADA") String codigo,
            @Schema(example = "Harris-Benedict revisada (Roza y Shizgal, 1984)") String nombre,
            @Schema(example = "1448.7") BigDecimal geb) {}

    public record MacrosResponse(Macro proteina, Macro lipidos, Macro hidratos, List<Aviso> avisos) {}

    public record Macro(
            @Schema(description = "% de las kcal", example = "20.0") BigDecimal porcentaje,
            @Schema(example = "80.0") BigDecimal gramos,
            @Schema(example = "320.0") BigDecimal kcal) {}

    public record Aviso(
            @Schema(example = "PROTEINA") String macronutriente,
            @Schema(example = "Proteínas: 40 % está por encima del rango de referencia (10–35 %).") String mensaje) {}
}
