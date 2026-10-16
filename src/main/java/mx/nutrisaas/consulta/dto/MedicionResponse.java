package mx.nutrisaas.consulta.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import mx.nutrisaas.calculos.dominio.ClasificacionImc;

@Schema(description = "Medición de una consulta con el IMC calculado")
public record MedicionResponse(
        @Schema(example = "68.50") BigDecimal pesoKg,
        @Schema(example = "162.0") BigDecimal tallaCm,
        @Schema(example = "80.0") BigDecimal cinturaCm,
        @Schema(example = "98.0") BigDecimal caderaCm,
        @Schema(example = "28.5") BigDecimal porcentajeGrasa,
        @Schema(description = "Calculado: peso / talla²", example = "26.1") BigDecimal imc,
        @Schema(description = "Clasificación de la OMS") Clasificacion clasificacionImc) {

    @Schema(description = "Clasificación del IMC")
    public record Clasificacion(
            @Schema(example = "PREOBESIDAD") ClasificacionImc codigo,
            @Schema(example = "Preobesidad") String etiqueta) {}
}
