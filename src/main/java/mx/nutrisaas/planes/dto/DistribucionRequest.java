package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Cuadrícula completa: reemplaza la distribución anterior. Las celdas en 0 se ignoran.")
public record DistribucionRequest(@NotNull(message = "Envía las celdas") @Valid List<Celda> celdas) {

    public record Celda(
            @Schema(example = "DESAYUNO") @NotBlank(message = "Indica el tiempo de comida") String tiempoComida,
            @Schema(example = "3") @NotNull(message = "Indica el subgrupo") Short subgrupoId,
            @Schema(description = "Múltiplo de 0.5", example = "2")
                    @NotNull(message = "Indica los equivalentes")
                    @DecimalMin(value = "0", message = "Los equivalentes no pueden ser negativos")
                    @DecimalMax(value = "99.5", message = "Son demasiados equivalentes")
                    BigDecimal equivalentes) {}
}
