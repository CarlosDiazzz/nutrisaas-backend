package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Cuadrícula guardada con totales por fila, energía por tiempo y adecuación; todo calculado")
public record DistribucionResponse(
        List<Celda> celdas,
        @Schema(description = "Total de equivalentes y kcal por subgrupo con equivalentes") List<Fila> filas,
        List<EnergiaPorTiempo> energiaPorTiempo,
        Totales totales,
        Adecuaciones adecuacion) {

    public record Celda(String tiempoComida, Short subgrupoId, BigDecimal equivalentes) {}

    public record Fila(Short subgrupoId, BigDecimal equivalentes, BigDecimal kcal) {}

    public record EnergiaPorTiempo(String tiempoComida, BigDecimal kcal) {}

    public record Totales(BigDecimal energiaKcal, BigDecimal proteinaG, BigDecimal lipidosG, BigDecimal hidratosG) {}

    public record Adecuacion(
            @Schema(example = "1607.5") BigDecimal real,
            @Schema(example = "1600.0") BigDecimal objetivo,
            @Schema(description = "real ÷ objetivo × 100", example = "100.5") BigDecimal porcentaje,
            @Schema(description = "true entre 90 y 110 %") boolean adecuada) {}

    public record Adecuaciones(Adecuacion energia, Adecuacion proteina, Adecuacion lipidos, Adecuacion hidratos) {}
}
