package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Alimento del catálogo: la cantidad indicada equivale a UN equivalente de su subgrupo")
public record AlimentoResponse(
        @Schema(example = "9") Long id,
        @Schema(example = "Tortilla de maíz") String nombre,
        @Schema(description = "Cantidad que equivale a un equivalente", example = "1.00") BigDecimal cantidad,
        UnidadResponse unidad,
        @Schema(description = "Peso bruto en gramos", example = "30.0") BigDecimal pesoBrutoG,
        @Schema(description = "Peso neto en gramos", example = "30.0") BigDecimal pesoNetoG,
        SubgrupoResponse subgrupo,
        @Schema(description = "Nombre del grupo del subgrupo", example = "Cereales y tubérculos") String grupoNombre) {}
