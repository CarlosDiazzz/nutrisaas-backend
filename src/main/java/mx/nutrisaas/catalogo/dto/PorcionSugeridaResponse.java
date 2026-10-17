package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Porción en gramos que equivale a un equivalente del subgrupo")
public record PorcionSugeridaResponse(
        @Schema(description = "Gramos de un equivalente; nulo si no se puede calcular (el nutriólogo debe capturarlos)", example = "108.7")
                BigDecimal gramosSugeridos,
        @Schema(description = "Nutriente con el que se calculó", example = "hidratos de carbono") String nutrienteReferencia,
        @Schema(description = "Lo que aporta la porción evaluada (sugerida o escrita por el nutriólogo)") AporteResponse aporte,
        @Schema(description = "Diferencia de energía contra el promedio del subgrupo, en %", example = "-3.2") BigDecimal desviacionEnergiaPct,
        @Schema(description = "true si la energía se aleja más de ±25 % del promedio del subgrupo") boolean seAlejaDelPromedio,
        @Schema(description = "Texto para mostrar al nutriólogo; nulo si no hay nada que avisar") String aviso) {

    public record AporteResponse(BigDecimal energiaKcal, BigDecimal proteinaG, BigDecimal lipidosG, BigDecimal hidratosG) {}
}
