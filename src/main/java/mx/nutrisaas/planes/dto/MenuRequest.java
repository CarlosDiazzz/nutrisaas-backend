package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Menú completo del plan: reemplaza el anterior. Un alimento repetido en el mismo día y tiempo suma sus equivalentes.")
public record MenuRequest(@NotNull(message = "Envía los alimentos del menú") @Valid List<Elemento> elementos) {

    public record Elemento(
            @Schema(description = "Lunes = 1 … domingo = 7", example = "1")
                    @NotNull(message = "Indica el día") @Min(value = 1, message = "El día va de 1 a 7") @Max(value = 7, message = "El día va de 1 a 7")
                    Integer diaSemana,
            @Schema(example = "DESAYUNO") @NotBlank(message = "Indica el tiempo de comida") String tiempoComida,
            @Schema(example = "9") @NotNull(message = "Indica el alimento") Long alimentoId,
            @Schema(description = "Múltiplo de 0.5", example = "2")
                    @NotNull(message = "Indica los equivalentes")
                    @DecimalMin(value = "0.5", message = "Los equivalentes deben ser al menos 0.5")
                    @DecimalMax(value = "99.5", message = "Son demasiados equivalentes")
                    BigDecimal equivalentes) {}
}
