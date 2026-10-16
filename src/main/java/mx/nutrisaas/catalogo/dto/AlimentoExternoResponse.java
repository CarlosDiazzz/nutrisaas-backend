package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;

@Schema(description = "Alimento de una base de datos abierta, con nutrientes por 100 g")
public record AlimentoExternoResponse(
        FuenteAlimento fuente,
        @Schema(description = "fdcId de USDA o código de barras de Open Food Facts", example = "1750340") String idExterno,
        @Schema(description = "Nombre original de la fuente (USDA viene en inglés)", example = "Apples, fuji, with skin, raw") String nombre,
        @Schema(example = "Ferrero") String marca,
        BigDecimal energiaKcal100g,
        BigDecimal proteinaG100g,
        BigDecimal lipidosG100g,
        BigDecimal hidratosG100g,
        @Schema(description = "true si el consultorio ya lo importó") boolean yaImportado) {}
