package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record CopiarDiaRequest(
        @Schema(description = "Día que se copia (lunes = 1)", example = "1") @NotNull(message = "Indica el día de origen") Integer origen,
        @Schema(description = "Días que se reemplazan con la copia", example = "[2, 3, 4, 5]")
                @NotEmpty(message = "Elige al menos un día de destino")
                List<Integer> destinos) {}
