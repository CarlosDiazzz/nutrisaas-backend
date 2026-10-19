package mx.nutrisaas.apppaciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Plan vigente del paciente para la app: requerimiento, menú de los 7 días y equivalentes por tiempo de comida")
public record PlanMovilResponse(@Schema(description = "Nulo si el paciente no tiene un plan vigente") Plan plan) {

    public record Plan(
            @Schema(example = "39") Long id,
            @Schema(example = "Plan febrero 2027") String nombre,
            @Schema(example = "1600.0") BigDecimal kcalObjetivo,
            @Schema(example = "20.0") BigDecimal proteinaPct,
            @Schema(example = "30.0") BigDecimal lipidosPct,
            @Schema(example = "50.0") BigDecimal hidratosPct,
            @Schema(example = "2027-02-16") LocalDate vigenteDesde,
            @Schema(description = "Nulo mientras el plan no tenga fecha de fin") LocalDate vigenteHasta,
            @Schema(description = "Siempre 7 entradas, de 1 (lunes) a 7 (domingo); un día sin alimentos trae `tiempos` vacío")
                    List<Dia> dias,
            @Schema(description = "Un bloque por tiempo de comida con equivalentes, en el orden del catálogo")
                    List<TiempoEquivalentes> equivalentes) {}

    public record Dia(@Schema(example = "1") int diaSemana, List<TiempoMenu> tiempos) {}

    public record TiempoMenu(
            @Schema(example = "DESAYUNO") String tiempoComida,
            @Schema(example = "Desayuno") String nombre,
            @Schema(description = "Energía del tiempo según la distribución del plan", example = "440.0") BigDecimal kcal,
            List<Alimento> alimentos) {}

    public record Alimento(
            @Schema(example = "Tortilla de maíz") String nombre,
            @Schema(description = "Cantidad ya multiplicada por los equivalentes, en fracciones legibles", example = "2 piezas")
                    String porcion,
            @Schema(description = "Avisos orientativos de alergia o intolerancia del paciente") List<Aviso> avisos) {}

    public record Aviso(
            @Schema(example = "Lactosa") String sustancia,
            @Schema(example = "INTOLERANCIA") String tipo) {}

    public record TiempoEquivalentes(
            @Schema(example = "DESAYUNO") String tiempoComida,
            @Schema(example = "Desayuno") String nombre,
            @Schema(example = "440.0") BigDecimal kcal,
            List<Equivalente> subgrupos) {}

    public record Equivalente(
            @Schema(example = "Cereales sin grasa") String subgrupo,
            @Schema(example = "Cereales y tubérculos") String grupo,
            @Schema(example = "2.0") BigDecimal equivalentes) {}
}
