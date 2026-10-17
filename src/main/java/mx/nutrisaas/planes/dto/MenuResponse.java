package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Menú del plan: una entrada por día y tiempo de comida con alimentos o equivalentes distribuidos")
public record MenuResponse(List<Tiempo> tiempos) {

    public record Tiempo(
            @Schema(example = "1") int diaSemana,
            @Schema(example = "COMIDA") String tiempoComida,
            List<Alimento> alimentos,
            @Schema(description = "Equivalentes usados contra distribuidos por subgrupo en este tiempo") List<Contador> contadores) {}

    public record Alimento(
            Long alimentoId,
            @Schema(example = "Tortilla de maíz") String nombre,
            @Schema(example = "2") BigDecimal equivalentes,
            @Schema(description = "Cantidad × equivalentes con su unidad", example = "2 piezas") String porcion,
            @Schema(description = "Cantidad de un equivalente (para recalcular la porción en el cliente)", example = "1.00") BigDecimal cantidadPorEquivalente,
            @Schema(example = "pieza") String unidad,
            Short subgrupoId,
            @Schema(description = "false si el alimento fue desactivado después de agregarse") boolean activo,
            @Schema(description = "Aviso orientativo; revisa la etiqueta del alimento") List<AvisoAlergia> avisos) {}

    public record AvisoAlergia(
            @Schema(example = "Lactosa") String sustancia,
            @Schema(example = "INTOLERANCIA") String tipo) {}

    public record Contador(
            Short subgrupoId,
            @Schema(example = "Aceites y grasas sin proteína") String subgrupo,
            @Schema(example = "0") BigDecimal usados,
            @Schema(example = "2") BigDecimal distribuidos) {}
}
