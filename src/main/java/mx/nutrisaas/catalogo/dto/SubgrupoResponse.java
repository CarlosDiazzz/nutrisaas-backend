package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Subgrupo de alimentos con su aporte promedio por equivalente (SMAE, 4.ª ed.)")
public record SubgrupoResponse(
        @Schema(example = "3") Short id,
        @Schema(example = "3") Short grupoId,
        @Schema(example = "Cereales sin grasa") String nombre,
        @Schema(description = "Energía por equivalente", example = "70.0") BigDecimal energiaKcal,
        @Schema(description = "Proteínas por equivalente (g)", example = "2.0") BigDecimal proteinaG,
        @Schema(description = "Lípidos por equivalente (g)", example = "0.0") BigDecimal lipidosG,
        @Schema(description = "Hidratos de carbono por equivalente (g)", example = "15.0") BigDecimal hidratosG) {}
