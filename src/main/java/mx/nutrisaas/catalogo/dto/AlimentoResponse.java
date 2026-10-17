package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;

@Schema(description = "Alimento del catálogo: la cantidad indicada equivale a UN equivalente de su subgrupo")
public record AlimentoResponse(
        @Schema(example = "9") Long id,
        @Schema(example = "Tortilla de maíz") String nombre,
        @Schema(description = "Cantidad que equivale a un equivalente", example = "1.00") BigDecimal cantidad,
        UnidadResponse unidad,
        @Schema(description = "Peso bruto en gramos", example = "30.0") BigDecimal pesoBrutoG,
        @Schema(description = "Peso neto en gramos", example = "30.0") BigDecimal pesoNetoG,
        SubgrupoResponse subgrupo,
        @Schema(description = "Nombre del grupo del subgrupo", example = "Cereales y tubérculos") String grupoNombre,
        @Schema(description = "Origen del alimento", example = "SMAE") FuenteAlimento fuente,
        @Schema(description = "Identificador en la fuente externa (fdcId o código de barras)", example = "169910") String fuenteId,
        @Schema(description = "true si es del consultorio (importado o propio); false si es del catálogo global") boolean delConsultorio,
        @Schema(description = "false si fue desactivado (sigue visible en los menús que ya lo usan)") boolean activo,
        @Schema(description = "Energía por 100 g según la fuente", example = "52.00") BigDecimal energiaKcal100g,
        @Schema(description = "Proteínas por 100 g según la fuente", example = "0.26") BigDecimal proteinaG100g,
        @Schema(description = "Lípidos por 100 g según la fuente", example = "0.17") BigDecimal lipidosG100g,
        @Schema(description = "Hidratos de carbono por 100 g según la fuente", example = "13.81") BigDecimal hidratosG100g) {}
